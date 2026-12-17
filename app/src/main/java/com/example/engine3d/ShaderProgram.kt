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
    val uTimeSec: Int
    val uMatMode: Int
    val uNightFactor: Int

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
        uTimeSec = GLES20.glGetUniformLocation(programId, "uTimeSec")
        uMatMode = GLES20.glGetUniformLocation(programId, "uMatMode")
        uNightFactor = GLES20.glGetUniformLocation(programId, "uNightFactor")
    }

    fun use(timeSec: Float = 0f, nightFactor: Float = 0f) {
        GLES20.glUseProgram(programId)
        GLES20.glUniform1f(uAlpha, 1.0f)
        GLES20.glUniform1f(uTimeSec, timeSec)
        GLES20.glUniform1f(uMatMode, MAT_TERRAIN)
        GLES20.glUniform1f(uNightFactor, nightFactor)
    }

    fun setMaterialMode(mode: Float) {
        GLES20.glUniform1f(uMatMode, mode)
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
        const val MAT_TERRAIN = 0.0f
        const val MAT_VEHICLE = 1.0f
        const val MAT_LIQUID = 2.0f
        const val MAT_EFFECT = 3.0f

        private const val VERTEX_SHADER = """
            uniform mat4 uMvpMatrix;
            uniform mat4 uModelMatrix;

            attribute vec3 aPosition;
            attribute vec3 aNormal;
            attribute vec3 aColor;
            attribute float aEmissive;

            varying vec3 vWorldPos;
            varying vec3 vLocalPos;
            varying vec3 vNormal;
            varying vec3 vColor;
            varying float vEmissive;

            void main() {
                vec4 worldPos = uModelMatrix * vec4(aPosition, 1.0);
                vWorldPos = worldPos.xyz;
                vLocalPos = aPosition;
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
            uniform float uTimeSec;
            uniform float uMatMode;
            uniform float uNightFactor;

            varying vec3 vWorldPos;
            varying vec3 vLocalPos;
            varying vec3 vNormal;
            varying vec3 vColor;
            varying float vEmissive;

            float hash21(vec2 p) {
                p = fract(p * vec2(123.34, 456.21));
                p += dot(p, p + 45.32);
                return fract(p.x * p.y);
            }

            float valueNoise(vec2 p) {
                vec2 i = floor(p);
                vec2 f = fract(p);
                f = f * f * (3.0 - 2.0 * f);
                float a = hash21(i);
                float b = hash21(i + vec2(1.0, 0.0));
                float c = hash21(i + vec2(0.0, 1.0));
                float d = hash21(i + vec2(1.0, 1.0));
                return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
            }

            void main() {
                vec3 n = normalize(vNormal);
                vec3 l = normalize(uLightDir);
                vec3 v = normalize(uCameraPos - vWorldPos);
                vec3 h = normalize(l + v);

                float emissiveAmt = clamp(vEmissive, 0.0, 1.0);

                // Mode 3: Additive / Volumetric beams & shadows (bypass heavy lighting)
                if (uMatMode > 2.5) {
                    float distEff = length(uCameraPos - vWorldPos);
                    float fogEff = clamp(1.0 - exp(-distEff * uFogDensity * 0.5), 0.0, 0.6);
                    vec3 effRgb = mix(vColor, uFogColor, fogEff * (1.0 - emissiveAmt));
                    gl_FragColor = vec4(effRgb, uAlpha);
                    return;
                }

                vec3 baseColor = vColor;
                float specPower = 36.0;
                float specStrength = 0.24;

                // Mode 0: Procedural Terrain, Grass, Gravel, Bark & Cliff Strata Texture
                if (uMatMode < 0.5 && emissiveAmt < 0.5) {
                    float nCoarse = valueNoise(vWorldPos.xz * 1.6 + vWorldPos.y * 0.7);
                    float nFine = valueNoise(vWorldPos.xy * 6.5 + vWorldPos.z * 3.1);
                    float grain = (nCoarse - 0.5) * 0.16 + (nFine - 0.5) * 0.10;
                    // Extra rock strata banding on vertical cliff walls (where abs(n.z) > 0.45)
                    float cliffMask = smoothstep(0.35, 0.85, abs(n.z));
                    float strata = sin(vWorldPos.y * 3.2 + nCoarse * 2.0) * 0.08 * cliffMask;
                    baseColor = clamp(baseColor * (1.0 + grain + strata), 0.0, 1.0);
                    specStrength = 0.10;
                } else if (uMatMode > 0.5 && uMatMode < 1.5) {
                    // Mode 1: Glossy Clearcoat Car Paint & Metallic Sheen
                    float microMetal = (valueNoise(vLocalPos.xy * 18.0) - 0.5) * 0.04;
                    baseColor = clamp(baseColor + microMetal, 0.0, 1.0);
                    specPower = 64.0;
                    specStrength = 0.52;
                } else if (uMatMode > 1.5 && uMatMode < 2.5) {
                    // Mode 2: Animated Water Ripples / Molten Magma Surface
                    float w1 = sin(vWorldPos.x * 1.8 + uTimeSec * 2.6 + vWorldPos.z * 1.2);
                    float w2 = cos(vWorldPos.z * 2.5 - uTimeSec * 2.1 + vWorldPos.x * 0.9);
                    float wave = (w1 + w2) * 0.5;
                    baseColor = clamp(baseColor * (1.0 + wave * 0.18), 0.0, 1.0);
                    n = normalize(n + vec3(wave * 0.12, 0.0, w2 * 0.10));
                    h = normalize(l + v);
                    specPower = 72.0;
                    specStrength = 0.65;
                }

                // Hemisphere sky/ground ambient + subtle cavity darkening
                float hemi = clamp(n.y * 0.5 + 0.5, 0.0, 1.0);
                vec3 ambient = mix(uAmbientBottom * 0.78, uAmbientTop, hemi);

                float ndotl = dot(n, l);
                float diff = max(ndotl, 0.0);
                float wrapBounce = max(dot(n, vec3(-l.x * 0.6, 0.45, l.z)), 0.0) * 0.22;

                float ndoth = max(dot(n, h), 0.0);
                float specSharp = pow(ndoth, specPower) * specStrength;
                float specBroad = pow(ndoth, 10.0) * (specStrength * 0.35);
                float rim = pow(1.0 - max(dot(n, v), 0.0), 2.8) * (uMatMode > 0.5 ? 0.26 : 0.14);

                float dayScale = mix(1.0, 0.38, clamp(uNightFactor, 0.0, 1.0));
                vec3 lit = baseColor * (ambient * 0.58 * dayScale + diff * 0.84 * dayScale + wrapBounce * dayScale) +
                           (vec3(1.0, 0.98, 0.94) * (specSharp + specBroad) * mix(1.0, 0.55, uNightFactor) + uAmbientTop * rim * dayScale);

                vec3 finalRgb = mix(lit, baseColor * (1.28 + uNightFactor * 0.22), emissiveAmt);

                float dist = length(uCameraPos - vWorldPos);
                float fogFactor = clamp(1.0 - exp(-dist * uFogDensity), 0.0, 0.88);
                finalRgb = mix(finalRgb, uFogColor, fogFactor * (1.0 - emissiveAmt * 0.75));

                gl_FragColor = vec4(finalRgb, uAlpha);
            }
        """
    }
}
