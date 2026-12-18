package com.example.engine3d

import android.opengl.GLES20
import android.util.Log
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

/**
 * Offscreen Framebuffer (FBO) post-processing pipeline for OpenGL ES 2.0:
 *  - True screen-space HDR Bloom halo around headlights, nitro flames, lava & sun
 *  - Radial Speed Motion Blur expanding from screen focus at high speed / nitro
 *  - Subtle chromatic edge fringe & cinematic vignette
 *
 * Gracefully falls back to direct screen rendering if FBO allocation fails on any GPU.
 */
class PostProcessPipeline {

    private var fboId = 0
    private var colorTexId = 0
    private var depthRbId = 0
    private var width = 0
    private var height = 0
    var isReady = false
        private set

    private val programId: Int
    private val aPos: Int
    private val aUv: Int
    private val uSceneTex: Int
    private val uTexelSize: Int
    private val uSpeedFactor: Int
    private val uNitroFactor: Int
    private val uNightFactor: Int

    private val quadBuffer: FloatBuffer

    init {
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, VERTEX_SHADER)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, FRAGMENT_SHADER)
        programId = GLES20.glCreateProgram()
        GLES20.glAttachShader(programId, vs)
        GLES20.glAttachShader(programId, fs)
        GLES20.glLinkProgram(programId)
        val status = IntArray(1)
        GLES20.glGetProgramiv(programId, GLES20.GL_LINK_STATUS, status, 0)
        if (status[0] == 0) {
            Log.e("PostProcessPipeline", "Link error: ${GLES20.glGetProgramInfoLog(programId)}")
        }
        GLES20.glDeleteShader(vs)
        GLES20.glDeleteShader(fs)

        aPos = GLES20.glGetAttribLocation(programId, "aPos")
        aUv = GLES20.glGetAttribLocation(programId, "aUv")
        uSceneTex = GLES20.glGetUniformLocation(programId, "uSceneTex")
        uTexelSize = GLES20.glGetUniformLocation(programId, "uTexelSize")
        uSpeedFactor = GLES20.glGetUniformLocation(programId, "uSpeedFactor")
        uNitroFactor = GLES20.glGetUniformLocation(programId, "uNitroFactor")
        uNightFactor = GLES20.glGetUniformLocation(programId, "uNightFactor")

        val quad = floatArrayOf(
            -1f, -1f, 0f, 0f,
             1f, -1f, 1f, 0f,
             1f,  1f, 1f, 1f,
            -1f, -1f, 0f, 0f,
             1f,  1f, 1f, 1f,
            -1f,  1f, 0f, 1f
        )
        quadBuffer = ByteBuffer.allocateDirect(quad.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .apply {
                put(quad)
                position(0)
            }
    }

    fun resize(w: Int, h: Int) {
        val safeW = w.coerceAtLeast(1)
        val safeH = h.coerceAtLeast(1)
        if (safeW == width && safeH == height && isReady) return

        releaseTargets()
        width = safeW
        height = safeH

        val fbos = IntArray(1)
        val texs = IntArray(1)
        val rbs = IntArray(1)

        GLES20.glGenFramebuffers(1, fbos, 0)
        GLES20.glGenTextures(1, texs, 0)
        GLES20.glGenRenderbuffers(1, rbs, 0)

        fboId = fbos[0]
        colorTexId = texs[0]
        depthRbId = rbs[0]

        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, colorTexId)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexImage2D(
            GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA,
            safeW, safeH, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null
        )

        GLES20.glBindRenderbuffer(GLES20.GL_RENDERBUFFER, depthRbId)
        GLES20.glRenderbufferStorage(GLES20.GL_RENDERBUFFER, GLES20.GL_DEPTH_COMPONENT16, safeW, safeH)

        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, fboId)
        GLES20.glFramebufferTexture2D(
            GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0,
            GLES20.GL_TEXTURE_2D, colorTexId, 0
        )
        GLES20.glFramebufferRenderbuffer(
            GLES20.GL_FRAMEBUFFER, GLES20.GL_DEPTH_ATTACHMENT,
            GLES20.GL_RENDERBUFFER, depthRbId
        )

        val fbStatus = GLES20.glCheckFramebufferStatus(GLES20.GL_FRAMEBUFFER)
        isReady = fbStatus == GLES20.GL_FRAMEBUFFER_COMPLETE && fboId != 0 && colorTexId != 0
        if (!isReady) {
            Log.w("PostProcessPipeline", "FBO incomplete (status=$fbStatus), falling back to direct render.")
            releaseTargets()
        }
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
        GLES20.glBindRenderbuffer(GLES20.GL_RENDERBUFFER, 0)
    }

    fun beginCapture() {
        if (!isReady) {
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
            return
        }
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, fboId)
        GLES20.glViewport(0, 0, width, height)
    }

    fun endCaptureAndRender(speedMs: Float, isNitroActive: Boolean, nightFactor: Float) {
        if (!isReady) return

        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
        GLES20.glViewport(0, 0, width, height)
        GLES20.glDisable(GLES20.GL_DEPTH_TEST)
        GLES20.glDisable(GLES20.GL_BLEND)

        GLES20.glUseProgram(programId)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, colorTexId)
        GLES20.glUniform1i(uSceneTex, 0)
        GLES20.glUniform2f(uTexelSize, 1f / width.coerceAtLeast(1), 1f / height.coerceAtLeast(1))
        GLES20.glUniform1f(uSpeedFactor, (speedMs / 26f).coerceIn(0f, 1.35f))
        GLES20.glUniform1f(uNitroFactor, if (isNitroActive) 1.0f else 0.0f)
        GLES20.glUniform1f(uNightFactor, nightFactor.coerceIn(0f, 1f))

        quadBuffer.position(0)
        GLES20.glEnableVertexAttribArray(aPos)
        GLES20.glVertexAttribPointer(aPos, 2, GLES20.GL_FLOAT, false, 16, quadBuffer)

        quadBuffer.position(2)
        GLES20.glEnableVertexAttribArray(aUv)
        GLES20.glVertexAttribPointer(aUv, 2, GLES20.GL_FLOAT, false, 16, quadBuffer)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 6)

        GLES20.glDisableVertexAttribArray(aPos)
        GLES20.glDisableVertexAttribArray(aUv)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
    }

    private fun releaseTargets() {
        if (fboId != 0) {
            GLES20.glDeleteFramebuffers(1, intArrayOf(fboId), 0)
            fboId = 0
        }
        if (colorTexId != 0) {
            GLES20.glDeleteTextures(1, intArrayOf(colorTexId), 0)
            colorTexId = 0
        }
        if (depthRbId != 0) {
            GLES20.glDeleteRenderbuffers(1, intArrayOf(depthRbId), 0)
            depthRbId = 0
        }
        isReady = false
    }

    private fun compileShader(type: Int, src: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, src)
        GLES20.glCompileShader(shader)
        val status = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            Log.e("PostProcessPipeline", "Compile error: ${GLES20.glGetShaderInfoLog(shader)}")
        }
        return shader
    }

    companion object {
        private const val VERTEX_SHADER = """
            attribute vec2 aPos;
            attribute vec2 aUv;
            varying vec2 vUv;
            void main() {
                vUv = aUv;
                gl_Position = vec4(aPos, 0.0, 1.0);
            }
        """

        private const val FRAGMENT_SHADER = """
            precision mediump float;

            uniform sampler2D uSceneTex;
            uniform vec2 uTexelSize;
            uniform float uSpeedFactor;
            uniform float uNitroFactor;
            uniform float uNightFactor;

            varying vec2 vUv;

            vec3 bloomSample(vec2 uv) {
                vec3 c = texture2D(uSceneTex, clamp(uv, vec2(0.002), vec2(0.998))).rgb;
                float luma = dot(c, vec3(0.299, 0.587, 0.114));
                float bright = smoothstep(0.68, 1.0, luma);
                return c * bright;
            }

            void main() {
                vec2 center = vec2(0.42, 0.46);
                vec2 dir = vUv - center;
                float dist = length(dir);

                // Radial Speed + Nitro Motion Blur (stronger toward screen edges)
                float blurAmt = (uSpeedFactor * 0.011 + uNitroFactor * 0.018) * smoothstep(0.18, 0.85, dist);
                vec2 stepUv = dir * blurAmt;

                vec3 col = texture2D(uSceneTex, vUv).rgb * 0.40;
                col += texture2D(uSceneTex, clamp(vUv - stepUv * 0.45, vec2(0.002), vec2(0.998))).rgb * 0.25;
                col += texture2D(uSceneTex, clamp(vUv - stepUv * 0.90, vec2(0.002), vec2(0.998))).rgb * 0.20;
                col += texture2D(uSceneTex, clamp(vUv - stepUv * 1.35, vec2(0.002), vec2(0.998))).rgb * 0.15;

                // Subtle chromatic speed fringe when nitro boosting
                if (uNitroFactor > 0.1) {
                    float ca = 0.0045 * dist * uNitroFactor;
                    float rShift = texture2D(uSceneTex, clamp(vUv + dir * ca, vec2(0.002), vec2(0.998))).r;
                    float bShift = texture2D(uSceneTex, clamp(vUv - dir * ca, vec2(0.002), vec2(0.998))).b;
                    col.r = mix(col.r, rShift, 0.38);
                    col.b = mix(col.b, bShift, 0.38);
                }

                // Multi-radius Screen-Space HDR Bloom halo
                vec2 b1 = uTexelSize * 3.5;
                vec2 b2 = uTexelSize * 7.5;
                vec3 bloom = vec3(0.0);
                bloom += bloomSample(vUv + vec2( b1.x,  0.0));
                bloom += bloomSample(vUv + vec2(-b1.x,  0.0));
                bloom += bloomSample(vUv + vec2( 0.0,   b1.y));
                bloom += bloomSample(vUv + vec2( 0.0,  -b1.y));
                bloom += bloomSample(vUv + vec2( b2.x,  b2.y)) * 0.7;
                bloom += bloomSample(vUv + vec2(-b2.x,  b2.y)) * 0.7;
                bloom += bloomSample(vUv + vec2( b2.x, -b2.y)) * 0.7;
                bloom += bloomSample(vUv + vec2(-b2.x, -b2.y)) * 0.7;
                bloom /= 6.8;

                col += bloom * (0.42 + uNitroFactor * 0.18 + uNightFactor * 0.16);

                // Cinematic Vignette + Subtle Contrast Grade
                float vig = 1.0 - smoothstep(0.45, 1.05, dist) * (0.24 + uNitroFactor * 0.12 + uNightFactor * 0.12);
                col *= vig;
                col = clamp(col, 0.0, 1.0);

                gl_FragColor = vec4(col, 1.0);
            }
        """
    }
}
