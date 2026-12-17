package com.honeypotato.pitchperfect

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import javax.net.ssl.HttpsURLConnection
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal const val checkpoint = "https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm/resolve/0cf3bf1bda4b23e529296ca85ea8ba97807e027c/gemma-4-E2B-it-gpu.litertlm"
private const val digest = "d3cfec6ae2e027a994e51366d44dbf522ec7531a4a35fbbfcd3e9cc9b927afc1"

internal enum class SetupProblem { Network, Space, Integrity, Unavailable }
internal class SetupException(val reason:SetupProblem):IOException()
internal fun partialModel(context:Context)=File(context.noBackupFilesDir,"gemma-e2b.download")
private val installing=Mutex()

internal fun checkRange(status:Int, header:String?, start:Long, length:Long, expected:Long):Boolean {
    if(status==HttpURLConnection.HTTP_OK && start==0L && (length==-1L || length==expected))return true
    return status==HttpURLConnection.HTTP_PARTIAL && start in 0 until expected &&
        header=="bytes $start-${expected-1}/$expected" && (length==-1L || length==expected-start)
}

internal suspend fun appendModel(input:InputStream,part:File,total:Long,progress:(Long)->Unit){
    var copied=part.length()
    var shown=copied
    val buffer=ByteArray(128*1024)
    java.io.FileOutputStream(part,true).use { out ->
        while(true){
            currentCoroutineContext().ensureActive()
            val n=input.read(buffer)
            if(n<0)break
            if(n>total-copied)throw SetupException(SetupProblem.Unavailable)
            out.write(buffer,0,n)
            copied+=n
            if(copied-shown>=1_000_000L || copied==total){
                progress(copied)
                shown=copied
            }
        }
    }
    if(copied!=total)throw SetupException(SetupProblem.Network)
}

internal suspend fun verifyModel(part:File,target:File,size:Long,expected:String){
    val sha=MessageDigest.getInstance("SHA-256")
    val buffer=ByteArray(256*1024)
    part.inputStream().use { input ->
        while(true){
            currentCoroutineContext().ensureActive()
            val n=input.read(buffer)
            if(n<0)break
            sha.update(buffer,0,n)
        }
    }
    val actual=sha.digest().joinToString(""){"%02x".format(it)}
    if(part.length()!=size || actual!=expected){
        part.delete()
        throw SetupException(SetupProblem.Integrity)
    }
    currentCoroutineContext().ensureActive()
    if(!part.renameTo(target))throw SetupException(SetupProblem.Space)
}

// Bind the request to the selected network. A dropped Wi-Fi connection must not
// silently switch a 2.34 GB transfer onto the user's mobile data plan.
internal suspend fun installModel(context:Context,allowMetered:Boolean,update:(Long,Boolean)->Unit)=
    withContext(Dispatchers.IO){
        installing.withLock{
            if(Gemma.ready(context))return@withLock
            val part=partialModel(context)
            if(part.length()>Gemma.SIZE)part.delete()
            val start=part.length()
            if(part.parentFile!!.usableSpace < Gemma.SIZE-start+150_000_000L)
                throw SetupException(SetupProblem.Space)
            if(start<Gemma.SIZE){
                val manager=context.getSystemService(ConnectivityManager::class.java)
                val net=manager.activeNetwork ?: throw SetupException(SetupProblem.Network)
                val caps=manager.getNetworkCapabilities(net)
                if(!allowMetered && caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)!=true)
                    throw SetupException(SetupProblem.Network)
                val connection=net.openConnection(URL(checkpoint)) as HttpsURLConnection
                try{
                    connection.connectTimeout=15000
                    connection.readTimeout=20000
                    connection.setRequestProperty("Accept-Encoding","identity")
                    if(start>0)connection.setRequestProperty("Range","bytes=$start-")
                    if(!checkRange(connection.responseCode,connection.getHeaderField("Content-Range"),
                            start,connection.contentLengthLong,Gemma.SIZE))
                        throw SetupException(SetupProblem.Unavailable)
                    connection.inputStream.use{appendModel(it,part,Gemma.SIZE){bytes->update(bytes,false)}}
                }finally{connection.disconnect()}
            }
            update(Gemma.SIZE,true)
            verifyModel(part,Gemma.weights(context),Gemma.SIZE,digest)
        }
    }
