package com.example.ui.preview3d

import android.content.Context
import android.graphics.Bitmap
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.GLUtils
import android.opengl.Matrix
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.example.model.ApparelDesign
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.ShortBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

private class GarmentGLRenderer(
    private val context: Context,
    initialDesign: ApparelDesign
) : GLSurfaceView.Renderer {

    @Volatile var yawDegrees: Float = -18f
    @Volatile var pitchDegrees: Float = 8f
    @Volatile var zoomScale: Float = 1.0f
    @Volatile var autoRotate: Boolean = true

    private var pendingDesign: ApparelDesign? = initialDesign
    private var mesh: MeshData = GarmentMeshBuilder.buildMesh(
        initialDesign.resolvedGarmentType(),
        initialDesign.resolvedFit()
    )
    private var pendingBitmap: Bitmap? = null

    private var vertexBuffer: FloatBuffer? = null
    private var indexBuffer: ShortBuffer? = null
    private var indexCount: Int = 0
    private var programId: Int = 0
    private var textureId: Int = 0

    private val modelMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val projMatrix = FloatArray(16)
    private val mvMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)

    fun updateDesign(design: ApparelDesign) {
        pendingDesign = design
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0.055f, 0.059f, 0.075f, 1.0f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)

        programId = createProgram(VERTEX_SHADER, FRAGMENT_SHADER)
        val texIds = IntArray(1)
        GLES20.glGenTextures(1, texIds, 0)
        textureId = texIds[0]
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureId)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)

        uploadMeshBuffers(mesh)
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        val aspect = width.toFloat() / height.coerceAtLeast(1).toFloat()
        Matrix.perspectiveM(projMatrix, 0, 36f, aspect, 0.5f, 12f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val designToSync = pendingDesign
        if (designToSync != null) {
            pendingDesign = null
            mesh = GarmentMeshBuilder.buildMesh(
                designToSync.resolvedGarmentType(),
                designToSync.resolvedFit()
            )
            uploadMeshBuffers(mesh)
            pendingBitmap?.recycle()
            pendingBitmap = GarmentTextureComposer.composeTexture(context, designToSync)
        }

        val bmp = pendingBitmap
        if (bmp != null && !bmp.isRecycled) {
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureId)
            GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0)
            bmp.recycle()
            pendingBitmap = null
        }

        if (autoRotate) {
            yawDegrees = (yawDegrees + 0.45f) % 360f
        }

        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        if (programId == 0 || vertexBuffer == null || indexBuffer == null) return

        val cameraDist = (3.1f / zoomScale.coerceIn(0.7f, 1.85f))
        Matrix.setLookAtM(viewMatrix, 0, 0f, 0.04f, cameraDist, 0f, -0.02f, 0f, 0f, 1f, 0f)

        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.rotateM(modelMatrix, 0, pitchDegrees.coerceIn(-40f, 40f), 1f, 0f, 0f)
        Matrix.rotateM(modelMatrix, 0, yawDegrees, 0f, 1f, 0f)

        Matrix.multiplyMM(mvMatrix, 0, viewMatrix, 0, modelMatrix, 0)
        Matrix.multiplyMM(mvpMatrix, 0, projMatrix, 0, mvMatrix, 0)

        GLES20.glUseProgram(programId)

        val aPos = GLES20.glGetAttribLocation(programId, "aPosition")
        val aNormal = GLES20.glGetAttribLocation(programId, "aNormal")
        val aTex = GLES20.glGetAttribLocation(programId, "aTexCoord")
        val uMvp = GLES20.glGetUniformLocation(programId, "uMVPMatrix")
        val uModel = GLES20.glGetUniformLocation(programId, "uModelMatrix")
        val uTex = GLES20.glGetUniformLocation(programId, "uTexture")

        GLES20.glUniformMatrix4fv(uMvp, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(uModel, 1, false, modelMatrix, 0)

        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureId)
        GLES20.glUniform1i(uTex, 0)

        val vb = vertexBuffer ?: return
        val strideBytes = 8 * 4

        vb.position(0)
        GLES20.glEnableVertexAttribArray(aPos)
        GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, strideBytes, vb)

        vb.position(3)
        GLES20.glEnableVertexAttribArray(aNormal)
        GLES20.glVertexAttribPointer(aNormal, 3, GLES20.GL_FLOAT, false, strideBytes, vb)

        vb.position(6)
        GLES20.glEnableVertexAttribArray(aTex)
        GLES20.glVertexAttribPointer(aTex, 2, GLES20.GL_FLOAT, false, strideBytes, vb)

        GLES20.glDrawElements(GLES20.GL_TRIANGLES, indexCount, GLES20.GL_UNSIGNED_SHORT, indexBuffer)

        GLES20.glDisableVertexAttribArray(aPos)
        GLES20.glDisableVertexAttribArray(aNormal)
        GLES20.glDisableVertexAttribArray(aTex)
    }

    private fun uploadMeshBuffers(meshData: MeshData) {
        vertexBuffer = ByteBuffer.allocateDirect(meshData.vertices.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .apply {
                put(meshData.vertices)
                position(0)
            }
        indexBuffer = ByteBuffer.allocateDirect(meshData.indices.size * 2)
            .order(ByteOrder.nativeOrder())
            .asShortBuffer()
            .apply {
                put(meshData.indices)
                position(0)
            }
        indexCount = meshData.indices.size
    }

    private fun createProgram(vertexSrc: String, fragmentSrc: String): Int {
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, vertexSrc)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fragmentSrc)
        val prog = GLES20.glCreateProgram()
        GLES20.glAttachShader(prog, vs)
        GLES20.glAttachShader(prog, fs)
        GLES20.glLinkProgram(prog)
        return prog
    }

    private fun compileShader(type: Int, source: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, source)
        GLES20.glCompileShader(shader)
        return shader
    }

    companion object {
        private const val VERTEX_SHADER = """
            uniform mat4 uMVPMatrix;
            uniform mat4 uModelMatrix;
            attribute vec3 aPosition;
            attribute vec3 aNormal;
            attribute vec2 aTexCoord;
            varying vec3 vNormal;
            varying vec2 vTexCoord;
            varying vec3 vWorldPos;
            void main() {
                vec4 worldPos = uModelMatrix * vec4(aPosition, 1.0);
                vWorldPos = worldPos.xyz;
                vNormal = normalize((uModelMatrix * vec4(aNormal, 0.0)).xyz);
                vTexCoord = aTexCoord;
                gl_Position = uMVPMatrix * vec4(aPosition, 1.0);
            }
        """

        private const val FRAGMENT_SHADER = """
            precision mediump float;
            uniform sampler2D uTexture;
            varying vec3 vNormal;
            varying vec2 vTexCoord;
            varying vec3 vWorldPos;
            void main() {
                vec4 texColor = texture2D(uTexture, vTexCoord);
                vec3 N = normalize(vNormal);
                if (!gl_FrontFacing) {
                    N = -N;
                }
                vec3 keyDir = normalize(vec3(0.55, 0.72, 0.88));
                vec3 fillDir = normalize(vec3(-0.75, 0.15, 0.45));
                vec3 viewDir = normalize(vec3(0.0, 0.0, 1.0));

                float keyDiff = max(dot(N, keyDir), 0.0);
                float fillDiff = max(dot(N, fillDir), 0.0);
                float fresnel = pow(1.0 - max(dot(N, viewDir), 0.0), 2.8);

                // Subtle studio cotton/fleece micro-weave grain
                float weave = 0.985 + 0.015 * sin(vTexCoord.x * 420.0) * cos(vTexCoord.y * 420.0);

                vec3 lit = texColor.rgb * weave * (0.42 + 0.56 * keyDiff + 0.24 * fillDiff)
                         + vec3(0.92, 0.85, 0.68) * fresnel * 0.11;

                gl_FragColor = vec4(clamp(lit, 0.0, 1.0), 1.0);
            }
        """
    }
}

@Composable
fun Garment3DPreviewDialog(
    design: ApparelDesign,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.background,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp)
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(24.dp))
                .testTag("preview_3d_dialog")
        ) {
            Garment3DViewportContent(
                design = design,
                onClose = onDismiss
            )
        }
    }
}

@Composable
fun Garment3DViewportContent(
    design: ApparelDesign,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val renderer = remember(context) { GarmentGLRenderer(context, design) }

    var yaw by remember { mutableFloatStateOf(-18f) }
    var pitch by remember { mutableFloatStateOf(8f) }
    var zoom by remember { mutableFloatStateOf(1.0f) }
    var autoSpin by remember { mutableStateOf(true) }

    LaunchedEffect(design) {
        renderer.updateDesign(design)
    }

    LaunchedEffect(autoSpin) {
        renderer.autoRotate = autoSpin
    }

    var glViewRef by remember { mutableStateOf<GLSurfaceView?>(null) }

    DisposableEffect(lifecycleOwner, glViewRef) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> glViewRef?.onResume()
                Lifecycle.Event.ON_PAUSE -> glViewRef?.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ViewInAr,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                Column {
                    Text(
                        text = design.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "3D STUDIO VIEW • ${design.resolvedGarmentType().label.uppercase()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("close_3d_preview_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Close 3D Preview",
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 12.dp)
                .clip(RoundedCornerShape(18.dp))
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp))
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, gestureZoom, _ ->
                        autoSpin = false
                        renderer.autoRotate = false
                        yaw = (if (autoSpin) yaw else renderer.yawDegrees) + pan.x * 0.42f
                        pitch = (renderer.pitchDegrees + pan.y * 0.30f).coerceIn(-38f, 38f)
                        zoom = (renderer.zoomScale * gestureZoom).coerceIn(0.75f, 1.75f)
                        renderer.yawDegrees = yaw
                        renderer.pitchDegrees = pitch
                        renderer.zoomScale = zoom
                    }
                }
        ) {
            AndroidView(
                factory = { ctx ->
                    GLSurfaceView(ctx).apply {
                        setEGLContextClientVersion(2)
                        setRenderer(renderer)
                        renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                        glViewRef = this
                    }
                },
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("garment_3d_gl_surface")
            )

            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp)
            ) {
                Text(
                    text = "Drag to orbit 360° • Pinch to zoom",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            MaterialTheme.colorScheme.background,
                            MaterialTheme.colorScheme.surface
                        )
                    )
                )
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = false,
                onClick = {
                    autoSpin = false
                    renderer.autoRotate = false
                    renderer.yawDegrees = 0f
                    renderer.pitchDegrees = 5f
                },
                label = { Text("Front") }
            )
            FilterChip(
                selected = false,
                onClick = {
                    autoSpin = false
                    renderer.autoRotate = false
                    renderer.yawDegrees = 180f
                    renderer.pitchDegrees = 5f
                },
                label = { Text("Back") }
            )
            FilterChip(
                selected = false,
                onClick = {
                    autoSpin = false
                    renderer.autoRotate = false
                    renderer.yawDegrees = -32f
                    renderer.pitchDegrees = 10f
                    renderer.zoomScale = 1.0f
                },
                label = { Text("3/4") }
            )
            Spacer(Modifier.weight(1f))
            FilterChip(
                selected = autoSpin,
                onClick = {
                    autoSpin = !autoSpin
                    renderer.autoRotate = autoSpin
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                label = { Text(if (autoSpin) "Spinning" else "Spin") },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.primary
                )
            )
        }
    }
}
