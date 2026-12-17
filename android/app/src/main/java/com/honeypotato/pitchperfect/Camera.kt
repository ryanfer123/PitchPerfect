package com.honeypotato.pitchperfect

import android.os.SystemClock
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.pose.PoseDetection
import com.google.mlkit.vision.pose.PoseLandmark
import com.google.mlkit.vision.pose.defaults.PoseDetectorOptions
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver

@androidx.annotation.OptIn(ExperimentalGetImage::class)
@Composable
internal fun CameraLayer(session:Rehearsal?,modifier:Modifier,coach:(Moment)->Unit={},status:(String)->Unit,fullScreen:Boolean=false){
    val onCue by rememberUpdatedState(coach)
    val onStatus by rememberUpdatedState(status)
    val context=LocalContext.current
    val owner=LocalLifecycleOwner.current
    val view=remember(context,fullScreen) { PreviewView(context).apply {
        implementationMode=PreviewView.ImplementationMode.COMPATIBLE
        scaleType=if(fullScreen)PreviewView.ScaleType.FILL_CENTER else PreviewView.ScaleType.FIT_CENTER
    } }
    AndroidView(factory={view},modifier=modifier)
    DisposableEffect(session,owner,view) {
        val main=ContextCompat.getMainExecutor(context)
        val sensors=context.getSystemService(SensorManager::class.java)
        var tracking:CameraStability?=null
        val coverage=PostureCoverage()
        val brightness=CameraBrightness()
        var bound=false
        val listener=object:SensorEventListener {
            override fun onAccuracyChanged(sensor:Sensor?,accuracy:Int) = Unit
            override fun onSensorChanged(event:SensorEvent) {
                val model=tracking ?: return
                val v=event.values
                if(v.size<3)return
                val now=SystemClock.elapsedRealtime()
                when(event.sensor.type){
                    Sensor.TYPE_ACCELEROMETER -> model.acceleration(now,v[0],v[1],v[2])
                    Sensor.TYPE_GYROSCOPE -> model.rotation(now,v[0],v[1],v[2])
                }
            }
        }
        fun stopTracking(){
            coverage.reset()
            brightness.reset()
            tracking=null
            sensors?.unregisterListener(listener)
        }
        fun startTracking(){
            if(!bound || tracking!=null)return
            tracking=CameraStability()
            sensors?.let { manager ->
                for(type in listOf(Sensor.TYPE_ACCELEROMETER,Sensor.TYPE_GYROSCOPE)){
                    runCatching {
                        manager.getDefaultSensor(type)?.let{sensor->
                            manager.registerListener(listener,sensor,SensorManager.SENSOR_DELAY_UI)
                        }
                    }
                }
            }
        }
        val observer=LifecycleEventObserver { _,event->
            when(event){
                Lifecycle.Event.ON_RESUME -> startTracking()
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_DESTROY -> stopTracking()
                else -> Unit
            }
        }
        owner.lifecycle.addObserver(observer)
        val detector=runCatching { PoseDetection.getClient(PoseDetectorOptions.Builder()
            .setDetectorMode(PoseDetectorOptions.STREAM_MODE).build()) }.getOrNull()
        val future=runCatching { ProcessCameraProvider.getInstance(context) }.getOrNull()
        var provider:ProcessCameraProvider?=null
        var active=true
        val preview=Preview.Builder().setTargetAspectRatio(AspectRatio.RATIO_4_3).build().apply { surfaceProviderCompat(view) }
        val analysis=ImageAnalysis.Builder().setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .setTargetResolution(android.util.Size(480,360)).build()
        if(future==null)onStatus("Camera unavailable")
        else future.addListener({
            if(active) runCatching {
                provider=future.get()
                if(detector!=null)analysis.setAnalyzer(main){ frame ->
                    val media=frame.image
                    val model=tracking
                    if(!active || media==null || model==null) frame.close()
                    else try {
                        // Sample before ML Kit consumes the image, only while the pose is lost.
                        val dark=if(model.status=="Show face and shoulders") runCatching {
                            frame.planes.firstOrNull()?.let { y ->
                                darkFraction(y.buffer,frame.width,frame.height,y.rowStride,y.pixelStride)
                            }
                        }.getOrNull() else null
                        val rotation=frame.imageInfo.rotationDegrees
                        session?.liveInputs?.camera{
                            frame.planes.firstOrNull()?.let{y->
                                previewLuma(y.buffer,frame.width,frame.height,y.rowStride,y.pixelStride,rotation)
                            }
                        }
                        val image=InputImage.fromMediaImage(media,rotation)
                        val width=if(rotation%180==0)media.width else media.height
                        val height=if(rotation%180==0)media.height else media.width
                        detector.process(image).addOnSuccessListener { pose ->
                            if(!active || tracking!==model) return@addOnSuccessListener
                            val now=SystemClock.elapsedRealtime()
                            fun reliable(id:Int) = pose.getPoseLandmark(id)?.let {
                                visiblePoint(it.position.x,it.position.y,it.inFrameLikelihood,width,height)
                            }
                            model.frame(
                                now, reliable(PoseLandmark.NOSE),
                                reliable(PoseLandmark.LEFT_EYE), reliable(PoseLandmark.RIGHT_EYE),
                                reliable(PoseLandmark.LEFT_SHOULDER), reliable(PoseLandmark.RIGHT_SHOULDER),
                                reliable(PoseLandmark.LEFT_WRIST), reliable(PoseLandmark.RIGHT_WRIST)
                            )?.let {
                                session?.visual?.compareAndSet(null, it)
                                onCue(it)
                            }
                            if(coverage.observe(now, model.status == "Posture on")) session?.postureObserved=true
                            onStatus(brightness.guidance(now,model.status,dark))
                        }.addOnFailureListener { if(active && tracking===model) {
                            coverage.reset()
                            brightness.reset()
                            onStatus("Pose unavailable")
                        } }
                            .addOnCompleteListener { frame.close() }
                    } catch(_:Exception){coverage.reset();brightness.reset();frame.close();onStatus("Pose unavailable")}
                }
                if(detector==null){
                    provider!!.bindToLifecycle(owner,CameraSelector.DEFAULT_FRONT_CAMERA,preview)
                    onStatus("Pose unavailable")
                }else{
                    try{
                        provider!!.bindToLifecycle(owner,CameraSelector.DEFAULT_FRONT_CAMERA,preview,analysis)
                        bound=true
                        if(owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) startTracking()
                    }catch(_:IllegalArgumentException){
                        // Some front cameras support preview alone but reject the analysis stream.
                        analysis.clearAnalyzer()
                        provider!!.unbind(preview,analysis)
                        provider!!.bindToLifecycle(owner,CameraSelector.DEFAULT_FRONT_CAMERA,preview)
                        onStatus("Pose unavailable")
                    }
                }
            }.onFailure { onStatus("Camera unavailable") }
        },main)
        onDispose {
            active=false
            owner.lifecycle.removeObserver(observer)
            stopTracking()
            analysis.clearAnalyzer()
            provider?.unbind(preview,analysis)
            detector?.close()
        }
    }
}

// ML Kit can estimate off-screen points. Never turn a guessed wrist or shoulder
// into a gesture cue or a posture baseline. Coordinates refer to the upright image.
internal fun visiblePoint(x:Float,y:Float,likelihood:Float,width:Int,height:Int):Landmark? {
    if(!(likelihood>.85f && x>=0 && y>=0 && x<width && y<height))return null
    // CameraX may negotiate another resolution. Keep posture thresholds in 480x360 units.
    val scale=360f/minOf(width,height)
    return Landmark(x*scale,y*scale)
}

private fun Preview.surfaceProviderCompat(view:PreviewView) = setSurfaceProvider(view.surfaceProvider)
