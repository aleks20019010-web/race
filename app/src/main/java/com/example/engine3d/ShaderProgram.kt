package com.example.engine3d

import android.opengl.GLES20
import android.util.Log

class ShaderProgram {
    val programId: Int
    val aPosition: Int
    val aNormal: Int
    val aColor: Int
    val aEmissive: Int

    val uMvpMatrix: Int
    val uModelMatrix: Int
    val uLightDir: Int
    val uCameraPos: Int
    val uFogColor: Int
    val uFogDensity: Int
    val uAmbientTop: Int
    val uAmbientBottom: Int
    val uAlpha: Int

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
            Log.e("ShaderProgram", "Link error: ${GLES20.glGetProgramInfoLog(programId)}")
        }
        GLES20.glDeleteShader(vs)
        GLES20.glDeleteShader(fs)

        aPosition = GLES20.glGetAttribLocation(programId, "aPosition")
        aNormal = GLES20.glGetAttribLocation(programId, "aNormal")
        aColor = GLES20.glGetAttribLocation(programId, "aColor")
        aEmissive = GLES20.glGetAttribLocation(programId, "aEmissive")

        uMvpMatrix = GLES20.glGetUniformLocation(programId, "uMvpMatrix")
        uModelMatrix = GLES20.glGetUniformLocation(programId, "uModelMatrix")
        uLightDir = GLES20.glGetUniformLocation(programId, "uLightDir")
        uCameraPos = GLES20.glGetUniformLocation(programId, "uCameraPos")
        uFogColor = GLES20.glGetUniformLocation(programId, "uFogColor")
        uFogDensity = GLES20.glGetUniformLocation(programId, "uFogDensity")
        uAmbientTop = GLES20.glGetUniformLocation(programId, "uAmbientTop")
        uAmbientBottom = GLES20.glGetUniformLocation(programId, "uAmbientBottom")
        uAlpha = GLES20.glGetUniformLocation(programId, "uAlpha")
    }

    fun use() {
        GLES20.glUseProgram(programId)
        GLES20.glUniform1f(uAlpha, 1.0f)
    }

    private fun compileShader(type: Int, src: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, src)
        GLES20.glCompileShader(shader)
        val status = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            Log.e("ShaderProgram", "Compile error: ${GLES20.glGetShaderInfoLog(shader)}")
        }
        return shader
    }

    companion object {
        private const val VERTEX_SHADER = """
            uniform mat4 uMvpMatrix;
            uniform mat4 uModelMatrix;

            attribute vec3 aPosition;
            attribute vec3 aNormal;
            attribute vec3 aColor;
            attribute float aEmissive;

            varying vec3 vWorldPos;
            varying vec3 vNormal;
            varying vec3 vColor;
            varying float vEmissive;

            void main() {
                vec4 worldPos = uModelMatrix * vec4(aPosition, 1.0);
                vWorldPos = worldPos.xyz;
                vNormal = normalize((uModelMatrix * vec4(aNormal, 0.0)).xyz);
                vColor = aColor;
                vEmissive = aEmissive;
                gl_Position = uMvpMatrix * vec4(aPosition, 1.0);
            }
        """

        private const val FRAGMENT_SHADER = """
            precision mediump float;

            uniform vec3 uLightDir;
            uniform vec3 uCameraPos;
            uniform vec3 uFogColor;
            uniform float uFogDensity;
            uniform vec3 uAmbientTop;
            uniform vec3 uAmbientBottom;
            uniform float uAlpha;

            varying vec3 vWorldPos;
            varying vec3 vNormal;
            varying vec3 vColor;
            varying float vEmissive;

            void main() {
                vec3 n = normalize(vNormal);
                vec3 l = normalize(uLightDir);
                vec3 v = normalize(uCameraPos - vWorldPos);
                vec3 h = normalize(l + v);

                // Hemisphere sky/ground ambient + subtle cavity darkening on undersides
                float hemi = clamp(n.y * 0.5 + 0.5, 0.0, 1.0);
                vec3 ambient = mix(uAmbientBottom * 0.78, uAmbientTop, hemi);

                // Key sun light + soft wrap bounce from opposite sky side
                float ndotl = dot(n, l);
                float diff = max(ndotl, 0.0);
                float wrapBounce = max(dot(n, vec3(-l.x * 0.6, 0.45, l.z)), 0.0) * 0.20;

                // Dual-lobe specular: crisp clearcoat + broad satin sheen
                float ndoth = max(dot(n, h), 0.0);
                float specSharp = pow(ndoth, 48.0) * 0.34;
                float specBroad = pow(ndoth, 10.0) * 0.12;
                float rim = pow(1.0 - max(dot(n, v), 0.0), 2.8) * 0.18;

                vec3 lit = vColor * (ambient * 0.58 + diff * 0.84 + wrapBounce) +
                           (vec3(1.0, 0.98, 0.94) * (specSharp + specBroad) + uAmbientTop * rim);

                float emissiveAmt = clamp(vEmissive, 0.0, 1.0);
                vec3 finalRgb = mix(lit, vColor * 1.28, emissiveAmt);

                // Smooth exponential distance fog with sun-horizon warmth
                float dist = length(uCameraPos - vWorldPos);
                float fogFactor = clamp(1.0 - exp(-dist * uFogDensity), 0.0, 0.88);
                finalRgb = mix(finalRgb, uFogColor, fogFactor * (1.0 - emissiveAmt * 0.75));

                gl_FragColor = vec4(finalRgb, uAlpha);
            }
        """
    }
}
