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
    val uSpeedFactor: Int
    val uDirtFactor: Int
    val uDirtColor: Int
    val uSwayAmp: Int
    val uHeadlightPos: Int
    val uHeadlightDir: Int
    val uHeadlightPower: Int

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
        uSpeedFactor = GLES20.glGetUniformLocation(programId, "uSpeedFactor")
        uDirtFactor = GLES20.glGetUniformLocation(programId, "uDirtFactor")
        uDirtColor = GLES20.glGetUniformLocation(programId, "uDirtColor")
        uSwayAmp = GLES20.glGetUniformLocation(programId, "uSwayAmp")
        uHeadlightPos = GLES20.glGetUniformLocation(programId, "uHeadlightPos")
        uHeadlightDir = GLES20.glGetUniformLocation(programId, "uHeadlightDir")
        uHeadlightPower = GLES20.glGetUniformLocation(programId, "uHeadlightPower")
    }

    fun use(timeSec: Float = 0f, nightFactor: Float = 0f, speedFactor: Float = 0f) {
        GLES20.glUseProgram(programId)
        GLES20.glUniform1f(uAlpha, 1.0f)
        GLES20.glUniform1f(uTimeSec, timeSec)
        GLES20.glUniform1f(uMatMode, MAT_TERRAIN)
        GLES20.glUniform1f(uNightFactor, nightFactor)
        GLES20.glUniform1f(uSpeedFactor, speedFactor)
        GLES20.glUniform1f(uDirtFactor, 0f)
        GLES20.glUniform3f(uDirtColor, 0.36f, 0.25f, 0.16f)
        GLES20.glUniform1f(uSwayAmp, 0f)
        GLES20.glUniform3f(uHeadlightPos, 0f, 0f, 0f)
        GLES20.glUniform3f(uHeadlightDir, 1f, 0f, 0f)
        GLES20.glUniform1f(uHeadlightPower, 0f)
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
        const val MAT_SHADOW = 4.0f

        private const val VERTEX_SHADER = """
            uniform mat4 uMvpMatrix;
            uniform mat4 uModelMatrix;
            uniform float uTimeSec;
            uniform float uSwayAmp;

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
                vec3 pos = aPosition;
                if (uSwayAmp > 0.001) {
                    float gust = sin(uTimeSec * 2.1 + pos.x * 0.42 + pos.z * 0.65) +
                                 cos(uTimeSec * 3.7 + pos.x * 1.1) * 0.35;
                    pos.x += gust * uSwayAmp;
                    pos.z += gust * uSwayAmp * 0.35;
                }
                vec4 worldPos = uModelMatrix * vec4(pos, 1.0);
                vWorldPos = worldPos.xyz;
                vLocalPos = pos;
                vNormal = normalize((uModelMatrix * vec4(aNormal, 0.0)).xyz);
                vColor = aColor;
                vEmissive = aEmissive;
                gl_Position = uMvpMatrix * vec4(pos, 1.0);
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
            uniform float uSpeedFactor;
            uniform float uDirtFactor;
            uniform vec3 uDirtColor;
            uniform vec3 uHeadlightPos;
            uniform vec3 uHeadlightDir;
            uniform float uHeadlightPower;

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

                // Mode 4: Soft Feathered Radial Ground Shadows
                if (uMatMode > 3.5) {
                    float distSh = length(uCameraPos - vWorldPos);
                    float fogSh = clamp(1.0 - exp(-distSh * uFogDensity * 0.7), 0.0, 0.75);
                    float softAlpha = uAlpha * (emissiveAmt * emissiveAmt) * (1.0 - fogSh);
                    gl_FragColor = vec4(vColor, softAlpha);
                    return;
                }

                // Mode 3: Additive / Volumetric bloom beams, aurora & weather streaks
                if (uMatMode > 2.5) {
                    float distEff = length(uCameraPos - vWorldPos);
                    float fogEff = clamp(1.0 - exp(-distEff * uFogDensity * 0.45), 0.0, 0.65);
                    vec3 effRgb = mix(vColor, uFogColor, fogEff * (1.0 - emissiveAmt * 0.75));
                    effRgb *= (1.0 + emissiveAmt * (1.8 + uSpeedFactor * 0.05));
                    float effAlpha = uAlpha * mix(0.25, 1.0, emissiveAmt);
                    gl_FragColor = vec4(effRgb, effAlpha);
                    return;
                }

                vec3 baseColor = vColor;
                float specPower = 48.0;
                float specStrength = 0.32;
                float fresnelBoost = 0.22;

                // Mode 0: Procedural Terrain, Road Gravel, Grass, Cliff Strata & Rock Fissures
                if (uMatMode < 0.5 && emissiveAmt < 0.5) {
                    vec2 triUv = mix(vWorldPos.xz, vWorldPos.xy + vec2(vWorldPos.z * 0.65, 0.0), smoothstep(0.25, 0.78, abs(n.z)));
                    float nCoarse = valueNoise(triUv * 1.35 + vWorldPos.y * 0.35);
                    float nMed = valueNoise(triUv * 4.8 - vec2(vWorldPos.y * 1.1, 0.0));
                    float nFine = valueNoise(triUv * 13.5);
                    float nMicro = valueNoise(triUv * 32.0);

                    float cliffMask = smoothstep(0.26, 0.78, abs(n.z) + abs(n.x) * 0.38);
                    float roadMask = smoothstep(2.25, 1.45, abs(vWorldPos.z)) * smoothstep(0.55, 0.85, abs(n.y));

                    // Sedimentary strata bands & rock fracture cracks on foreground cliffs & slopes
                    float strataWave = sin(vWorldPos.y * 4.2 + nCoarse * 3.1 + vWorldPos.x * 0.25);
                    float strata = strataWave * 0.16 * cliffMask;
                    float crack = 1.0 - smoothstep(0.0, 0.16, abs(nMed - 0.5));
                    float fissure = crack * 0.18 * (0.35 + 0.65 * cliffMask);

                    // Crisp pebble/gravel grain + longitudinal wheel ruts on the road & shoulders
                    float gravel = (nFine - 0.5) * 0.24 + (nMicro - 0.5) * 0.18 + (nMed - 0.5) * 0.18 + (nCoarse - 0.5) * 0.16;
                    float tireRut = (exp(-pow((abs(vWorldPos.z) - 0.72) * 3.2, 2.0)) * 0.11) * roadMask;
                    float pebbleBump = (nMicro - 0.5) * 0.28 + (nFine - 0.5) * 0.34;

                    float bumpX = pebbleBump + (nCoarse - 0.5) * 0.22;
                    float bumpY = (nFine - 0.5) * 0.24 * cliffMask;
                    float bumpZ = (nMed - 0.5) * 0.34 + (nMicro - 0.5) * 0.22;
                    n = normalize(n + vec3(bumpX, bumpY, bumpZ));
                    h = normalize(l + v);

                    float texMod = 1.0 + gravel + strata - fissure - tireRut;
                    baseColor = clamp(baseColor * texMod, 0.0, 1.0);
                    specPower = mix(28.0, 56.0, roadMask);
                    specStrength = mix(0.14, 0.24, roadMask);
                    fresnelBoost = mix(0.14, 0.20, roadMask);
                } else if (uMatMode > 0.5 && uMatMode < 1.5) {
                    // Mode 1: Automotive Metallic Clearcoat, Specular Sheen & Procedural Mud/Dust Splatters
                    float microMetal = (valueNoise(vLocalPos.xy * 24.0 + vLocalPos.z * 15.0) - 0.5) * 0.04;
                    baseColor = clamp(baseColor + microMetal, 0.0, 1.0);
                    float dirtNoise = valueNoise(vLocalPos.xy * 7.5 + vLocalPos.z * 6.0);
                    float lowMask = smoothstep(0.42, -0.18, vLocalPos.y);
                    float splatter = smoothstep(0.42, 0.78, dirtNoise + lowMask * 0.42) * clamp(uDirtFactor, 0.0, 0.85);
                    baseColor = mix(baseColor, uDirtColor, splatter);
                    specPower = mix(110.0, 26.0, splatter);
                    specStrength = mix(0.82, 0.18, splatter);
                    fresnelBoost = mix(0.55, 0.12, splatter);
                } else if (uMatMode > 1.5 && uMatMode < 2.5) {
                    // Mode 2: Animated Water Ripples, Shoreline Surf Foam & Road Puddle Sheen
                    float w1 = sin(vWorldPos.x * 1.9 + uTimeSec * 2.6 + vWorldPos.z * 1.4);
                    float w2 = cos(vWorldPos.z * 2.7 - uTimeSec * 2.2 + vWorldPos.x * 1.1);
                    float w3 = sin((vWorldPos.x - vWorldPos.z) * 3.4 + uTimeSec * 1.8);
                    float wave = (w1 + w2 + w3 * 0.5) * 0.4;
                    baseColor = clamp(baseColor * (1.0 + wave * 0.24), 0.0, 1.0);

                    // Shoreline surf foam lapping against foreground slope (z ~ 4.5..6.3)
                    float shoreWave = sin(vWorldPos.x * 0.9 + uTimeSec * 2.4) * 0.28;
                    float shoreFoamMask = smoothstep(6.2 + shoreWave, 4.95 + shoreWave, vWorldPos.z) *
                                          smoothstep(4.2, 4.7, vWorldPos.z) * (1.0 - emissiveAmt);
                    float foamPattern = smoothstep(0.35, 0.75, valueNoise(vWorldPos.xz * 3.8 + vec2(uTimeSec * 0.4, 0.0)));
                    baseColor = mix(baseColor, vec3(0.92, 0.98, 1.0), shoreFoamMask * foamPattern * 0.78);

                    n = normalize(n + vec3(wave * 0.18, 0.0, (w2 - w3 * 0.4) * 0.16));
                    h = normalize(l + v);
                    specPower = 120.0;
                    specStrength = 0.95;
                    fresnelBoost = 0.76;
                }

                float hemi = clamp(n.y * 0.5 + 0.5, 0.0, 1.0);
                vec3 ambient = mix(uAmbientBottom * 0.75, uAmbientTop, hemi);

                float ndotl = dot(n, l);
                float diff = max(ndotl, 0.0);
                float wrapDiff = max((ndotl + 0.35) / 1.35, 0.0) * 0.28;
                float bounce = max(dot(n, vec3(-l.x * 0.55, 0.42, l.z)), 0.0) * 0.25;

                float ndoth = max(dot(n, h), 0.0);
                float specSharp = pow(ndoth, specPower) * specStrength;
                float specBroad = pow(ndoth, 12.0) * (specStrength * 0.42);

                float ndotv = max(dot(n, v), 0.0);
                float fresnel = pow(1.0 - ndotv, 2.6);
                vec3 skyRefl = mix(uAmbientTop, vec3(1.0, 0.99, 0.96), 0.48) * (fresnel * fresnelBoost);

                float dayScale = mix(1.0, 0.35, clamp(uNightFactor, 0.0, 1.0));
                vec3 lit = baseColor * (ambient * 0.52 * dayScale + (diff * 0.85 + wrapDiff + bounce) * dayScale) +
                           (vec3(1.0, 0.97, 0.92) * (specSharp + specBroad) * mix(1.0, 0.58, uNightFactor) + skyRefl * dayScale);

                // Dynamic night headlight cone illumination on road, cliffs, bridges & props
                if (uHeadlightPower > 0.01) {
                    vec3 toFrag = vWorldPos - uHeadlightPos;
                    float spotDist = length(toFrag);
                    vec3 spotDirNorm = toFrag / max(spotDist, 0.001);
                    float spotCone = smoothstep(0.76, 0.96, dot(spotDirNorm, normalize(uHeadlightDir)));
                    float spotAtten = 1.0 / (1.0 + spotDist * 0.065 + spotDist * spotDist * 0.0075);
                    float facing = mix(0.45, 1.0, max(dot(n, -spotDirNorm), 0.0));
                    lit += baseColor * vec3(1.0, 0.96, 0.80) * (spotCone * spotAtten * facing * uHeadlightPower * 2.25) +
                           vec3(1.0, 0.96, 0.82) * (spotCone * spotAtten * uHeadlightPower * 0.24);
                }

                // Volumetric God Rays & Sun Shaft Scattering
                float sunScatter = pow(max(dot(v, l), 0.0), 18.0) * 0.38 * (1.0 - uNightFactor * 0.85);
                lit += uFogColor * sunScatter;

                // Filmic curve + Bloom glow threshold for high-intensity highlights
                lit = lit / (vec3(1.0) + lit * 0.12);
                vec3 bloom = max(lit - vec3(0.70), vec3(0.0)) * 0.72;
                lit += bloom;

                vec3 finalRgb = mix(lit, baseColor * (1.30 + uNightFactor * 0.28) * (1.0 + emissiveAmt * 1.5), emissiveAmt);

                float dist = length(uCameraPos - vWorldPos);
                float fogFactor = clamp(1.0 - exp(-dist * uFogDensity * (1.0 + uSpeedFactor * 0.01)), 0.0, 0.90);
                finalRgb = mix(finalRgb, uFogColor, fogFactor * (1.0 - emissiveAmt * 0.75));

                gl_FragColor = vec4(finalRgb, uAlpha);
            }
        """
    }
}
