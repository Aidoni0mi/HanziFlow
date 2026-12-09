package com.hanziflow.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.AudioAttributes
import android.media.MediaRecorder
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.hanziflow.core.decodeStrictUtf8Text
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.coroutines.ensureActive
import kotlin.coroutines.coroutineContext
import java.io.File
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.UUID
import java.util.concurrent.atomic.AtomicReference

class Speech(context:Context) {
    private var engine: TextToSpeech?=null
    private data class Playback(val id:String,val finish:(Boolean)->Unit)
    private val pending=AtomicReference<Playback?>(null)
    private val main=Handler(Looper.getMainLooper())
    @Volatile var available=false; private set

    init {
        engine=TextToSpeech(context.applicationContext) { status ->
            // Post initialization so even a synchronous engine failure cannot race the assignment.
            main.post {
                val t=engine ?: return@post
                if(status!=TextToSpeech.SUCCESS)return@post
                val voice=t.voices?.filter { it.locale.language=="zh" && it.locale.country in listOf("CN","SG") && !it.isNetworkConnectionRequired }?.maxByOrNull{it.quality}
                if(voice!=null && t.setVoice(voice)==TextToSpeech.SUCCESS){
                    t.setOnUtteranceProgressListener(object:UtteranceProgressListener(){
                        override fun onStart(utteranceId:String){}
                        override fun onDone(utteranceId:String){complete(utteranceId,true)}
                        @Suppress("OVERRIDE_DEPRECATION")
                        override fun onError(utteranceId:String){complete(utteranceId,false)}
                        override fun onStop(utteranceId:String,interrupted:Boolean){complete(utteranceId,false)}
                    })
                    available=true
                }
            }
        }
    }

    private fun complete(id:String,success:Boolean){
        val job=pending.get() ?: return
        if(job.id==id && pending.compareAndSet(job,null))main.post{job.finish(success)}
    }

    fun say(text:String,speed:Float=1f,onFinished:((Boolean)->Unit)?=null):Boolean {
        if(!available)return false
        val t=engine ?: return false
        val id=UUID.randomUUID().toString()
        pending.getAndSet(onFinished?.let{Playback(id,it)})?.let{previous->main.post{previous.finish(false)}}
        t.setSpeechRate(speed)
        val accepted=t.speak(text,TextToSpeech.QUEUE_FLUSH,null,id)==TextToSpeech.SUCCESS
        if(!accepted)complete(id,false)
        return accepted
    }

    fun stop(){
        pending.getAndSet(null)?.let{previous->main.post{previous.finish(false)}}
        engine?.stop()
    }

    fun close(){available=false;stop();engine?.shutdown();engine=null}
}
object VoiceRecorder {
    const val SR=16000
    @android.annotation.SuppressLint("MissingPermission")
    suspend fun record(seconds:Int=3):ShortArray=withContext(Dispatchers.IO) {
        require(seconds in 1..15); val min=AudioRecord.getMinBufferSize(SR,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT); require(min>0){"Микрофон недоступен"}
        val rec=AudioRecord(MediaRecorder.AudioSource.MIC,SR,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT,maxOf(min,4096)); val samples=ShortArray(SR*seconds); var offset=0
        try { check(rec.state==AudioRecord.STATE_INITIALIZED); rec.startRecording(); while(offset<samples.size) { coroutineContext.ensureActive(); val n=rec.read(samples,offset,minOf(1024,samples.size-offset)); check(n>0){"Ошибка записи: $n"}; offset+=n }; samples }
        finally { if(rec.recordingState==AudioRecord.RECORDSTATE_RECORDING) rec.stop(); rec.release() }
    }
    suspend fun play(samples:ShortArray)=withContext(Dispatchers.IO) {
        require(samples.isNotEmpty()); val track=AudioTrack.Builder().setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()).setAudioFormat(AudioFormat.Builder().setSampleRate(SR).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build()).setBufferSizeInBytes(samples.size*2).setTransferMode(AudioTrack.MODE_STATIC).build()
        try { check(track.write(samples,0,samples.size)==samples.size); track.play(); kotlinx.coroutines.delay(samples.size*1000L/SR+100) } finally { track.release() }
    }
}
class LibraryFiles(private val context:Context) {
    private val root=File(context.filesDir,"books").apply{mkdirs()}
    fun file(b:Book)=File(root,b.id)
    suspend fun import(uri:Uri):Book {
        // Ownership survives the IO -> caller handoff, which can itself be cancelled after a successful copy.
        val created=AtomicReference<File?>(null)
        try {
            return withContext(Dispatchers.IO) {
                val resolver=context.contentResolver
                val name=resolver.query(uri,arrayOf(OpenableColumns.DISPLAY_NAME),null,null,null)?.use { if(it.moveToFirst()) it.getString(0) else null }?.take(200)?:"Файл"
                val mime=resolver.getType(uri)
                val kind=when {
                    mime=="application/pdf" || name.endsWith(".pdf",true)->"pdf"
                    mime=="text/plain"||name.endsWith(".txt",true)->"txt"
                    else->error("Пока поддерживаются PDF и TXT")
                }
                val b=Book(UUID.randomUUID().toString(),name,kind)
                val out=file(b)
                val limit=if(kind=="pdf") 150L*1024*1024 else 2L*1024*1024
                resolver.openInputStream(uri)?.use { input ->
                    // Never overwrite or clean up a pre-existing file, even in the event of an ID collision.
                    check(out.createNewFile()){"Не удалось создать локальный файл"}
                    created.set(out)
                    out.outputStream().use { output ->
                        val buf=ByteArray(65536)
                        var total=0L
                        while(true){
                            coroutineContext.ensureActive()
                            val n=input.read(buf)
                            if(n<0)break
                            total+=n
                            require(total<=limit){"Превышен размер файла"}
                            output.write(buf,0,n)
                        }
                    }
                }?:error("Файл недоступен")
                coroutineContext.ensureActive()
                if(kind=="pdf") {
                    require(out.inputStream().use{val h=ByteArray(5); it.read(h)==5 && String(h,Charsets.US_ASCII)=="%PDF-"}){"Неверный PDF"}
                    ParcelFileDescriptor.open(out,ParcelFileDescriptor.MODE_READ_ONLY).use { fd->PdfRenderer(fd).use{require(it.pageCount>0)} }
                } else {
                    out.inputStream().use { decodeStrictUtf8Text(it.readBoundedBytes(2*1024*1024,"Превышен размер файла")) }
                }
                b
            }
        } catch(e:Throwable) {
            created.get()?.let { ownedFile ->
                try {
                    withContext(NonCancellable+Dispatchers.IO) {
                        check(deleteIfPresent(ownedFile)){"Не удалось удалить незавершённый импорт"}
                    }
                } catch(cleanup:Throwable) {
                    if(cleanup!==e)e.addSuppressed(cleanup)
                }
            }
            throw e
        }
    }
    suspend fun pdf(b:Book,page:Int):Pair<Bitmap,Int> =withContext(Dispatchers.IO){ ParcelFileDescriptor.open(file(b),ParcelFileDescriptor.MODE_READ_ONLY).use { fd-> PdfRenderer(fd).use { renderer-> renderer.openPage(page.coerceIn(0,renderer.pageCount-1)).use { p-> val width=minOf(1200,p.width*2); val height=(width.toDouble()*p.height/p.width).toInt().coerceIn(1,2400); val bitmap=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888); bitmap.eraseColor(android.graphics.Color.WHITE); p.render(bitmap,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY); bitmap to renderer.pageCount } } } }
    suspend fun text(b:Book)=withContext(Dispatchers.IO){file(b).inputStream().use { decodeStrictUtf8Text(it.readBoundedBytes(2*1024*1024,"Превышен размер файла")) }}
    fun delete(b:Book)=deleteIfPresent(file(b))
}

/** Missing files count as already deleted, so stale library rows can still be removed. */
private fun deleteIfPresent(file:File):Boolean=file.delete()||!file.exists()

private suspend fun InputStream.readBoundedBytes(maxBytes:Int,tooLarge:String):ByteArray {
    require(maxBytes>0){"Неверное ограничение размера"}
    val bytes=ByteArrayOutputStream(minOf(maxBytes,8192))
    val buffer=ByteArray(8192)
    var total=0
    while(true){
        coroutineContext.ensureActive()
        val count=read(buffer)
        if(count<0)break
        require(count<=maxBytes-total){tooLarge}
        total+=count
        bytes.write(buffer,0,count)
    }
    return bytes.toByteArray()
}

suspend fun readLocalDialogueText(context:Context,uri:Uri,maxBytes:Int=64*1024):String=withContext(Dispatchers.IO){
    require(maxBytes>0){"Неверное ограничение размера"}
    val bytes=context.contentResolver.openInputStream(uri)?.use { it.readBoundedBytes(maxBytes,"TXT диалога превышает 64 КБ") }?:error("Файл недоступен")
    decodeStrictUtf8Text(bytes)
}
