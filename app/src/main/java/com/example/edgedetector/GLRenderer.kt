package com.example.edgedetector

import android.content.Context
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

class GLRenderer(private val ctx: Context) : GLSurfaceView.Renderer {
    private var textureId = -1
    @Volatile private var frameBuffer: ByteArray? = null
    @Volatile private var frameWidth = 0
    @Volatile private var frameHeight = 0

    private val vertexCoords = floatArrayOf(-1f,1f,0f, -1f,-1f,0f, 1f,1f,0f, 1f,-1f,0f)
    private val texCoords = floatArrayOf(0f,0f, 0f,1f, 1f,0f, 1f,1f)
    private lateinit var vBuffer: FloatBuffer; private lateinit var tBuffer: FloatBuffer
    private var program = 0

    override fun onSurfaceCreated(gl: javax.microedition.khronos.opengles.GL10?, config: javax.microedition.khronos.egl.EGLConfig?) {
        vBuffer = ByteBuffer.allocateDirect(vertexCoords.size*4).order(ByteOrder.nativeOrder()).asFloatBuffer(); vBuffer.put(vertexCoords).position(0)
        tBuffer = ByteBuffer.allocateDirect(texCoords.size*4).order(ByteOrder.nativeOrder()).asFloatBuffer(); tBuffer.put(texCoords).position(0)
        program = createProgram(VERT_SHADER, FRAG_SHADER); textureId = createTexture(); GLES20.glClearColor(0f,0f,0f,1f)
    }

    override fun onSurfaceChanged(gl: javax.microedition.khronos.opengles.GL10?, width: Int, height: Int) { GLES20.glViewport(0,0,width,height) }

    override fun onDrawFrame(gl: javax.microedition.khronos.opengles.GL10?) {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
        val fb = frameBuffer ?: return; if (frameWidth==0 || frameHeight==0) return
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureId)
        val buf = ByteBuffer.allocateDirect(fb.size).order(ByteOrder.nativeOrder()); buf.put(fb).position(0)
        GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, frameWidth, frameHeight, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, buf)
        GLES20.glUseProgram(program)
        val posLoc = GLES20.glGetAttribLocation(program, "a_Position"); val texLoc = GLES20.glGetAttribLocation(program, "a_TexCoord"); val texUniform = GLES20.glGetUniformLocation(program, "u_Texture")
        GLES20.glEnableVertexAttribArray(posLoc); GLES20.glVertexAttribPointer(posLoc,3, GLES20.GL_FLOAT,false,0, vBuffer)
        GLES20.glEnableVertexAttribArray(texLoc); GLES20.glVertexAttribPointer(texLoc,2, GLES20.GL_FLOAT,false,0, tBuffer)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0); GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureId); GLES20.glUniform1i(texUniform,0)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        GLES20.glDisableVertexAttribArray(posLoc); GLES20.glDisableVertexAttribArray(texLoc)
    }

    fun updateFrame(rgba: ByteArray, width: Int, height: Int) { frameBuffer = rgba; frameWidth = width; frameHeight = height }

    private fun createTexture(): Int { val tex = IntArray(1); GLES20.glGenTextures(1, tex, 0); GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, tex[0]); GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_NEAREST); GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_NEAREST); GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE); GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE); return tex[0] }

    private fun loadShader(type: Int, src: String): Int { val shader = GLES20.glCreateShader(type); GLES20.glShaderSource(shader, src); GLES20.glCompileShader(shader); return shader }

    private fun createProgram(vs: String, fs: String): Int { val v = loadShader(GLES20.GL_VERTEX_SHADER, vs); val f = loadShader(GLES20.GL_FRAGMENT_SHADER, fs); val p = GLES20.glCreateProgram(); GLES20.glAttachShader(p,v); GLES20.glAttachShader(p,f); GLES20.glLinkProgram(p); return p }

    companion object {
        private const val VERT_SHADER = """
            attribute vec4 a_Position;
            attribute vec2 a_TexCoord;
            varying vec2 v_TexCoord;
            void main() { gl_Position = a_Position; v_TexCoord = a_TexCoord; }
        """
        private const val FRAG_SHADER = """
            precision mediump float;
            varying vec2 v_TexCoord;
            uniform sampler2D u_Texture;
            void main() { gl_FragColor = texture2D(u_Texture, v_TexCoord); }
        """
    }
}
