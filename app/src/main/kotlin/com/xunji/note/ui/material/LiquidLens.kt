package com.xunji.note.ui.material

import com.haooz.softglass.backdrop.GlassEffectScope
import com.haooz.softglass.backdrop.effects.runtimeShaderEffect
import com.haooz.softglass.shape.G2CapsuleField
import com.haooz.softglass.shape.G2CapsuleGeometry
import com.haooz.softglass.shape.G2SdfCommon

/**
 * 液态滑块透镜：把滑块采样到的内容按「胶囊边缘 + 中心径向」做位移折射，
 * 按压越深位移越大、色散越明显 —— 就是 Pexiov（Rinrroy）那颗果冻滑块的核心。
 *
 * shader 与 Pexiov 的 `LIQUID_LENS_SHADER` 逐字节同源（几何辅助函数复用 SoftGlass 的
 * [G2SdfCommon.HELPERS_GLSL] / [G2CapsuleField.SDF_GLSL]，胶囊几何也走同一条 SDF）。
 *
 * 只在 [GlassSafety.lensOk] 为真时才调用（用不了就只留跟手滑块，不加折射）。
 */
internal val LIQUID_LENS_SHADER = """
uniform shader content;
uniform float2 size;
uniform float refractionHeight;
uniform float refractionAmount;
uniform float depthEffect;
uniform float dispersion;
uniform float uCapEdge;
uniform float4 uCapBez;
uniform float2 uCapA;
uniform float uCapR;
""" + G2SdfCommon.HELPERS_GLSL + G2CapsuleField.SDF_GLSL + """
float lensSd(float2 p, float2 halfSize, out float2 nrm) {
    float2 q = float2(halfSize.x - uCapR - abs(p.x), abs(p.y));
    float2 ln;
    float sd = capsuleEndSd(q, ln);
    nrm = float2(p.x < 0.0 ? ln.x : -ln.x, p.y < 0.0 ? -ln.y : ln.y);
    return sd;
}

float circleMap(float x) {
    return 1.0 - sqrt(max(1.0 - x * x, 0.0));
}

half4 main(float2 coord) {
    float2 halfSize = size * 0.5;
    float2 centered = coord - halfSize;
    float h = max(refractionHeight, 1e-3);

    float2 nrm;
    float sd = lensSd(centered, halfSize, nrm);
    if (-sd >= h) {
        return content.eval(coord);
    }

    float ramp = circleMap(clamp(1.0 + sd / h, 0.0, 1.0));
    float d = ramp * refractionAmount;
    float2 dir = nrm + depthEffect * centered / max(length(centered), 1e-4);
    dir = dir / max(length(dir), 1e-4);
    float2 uv = coord + d * dir;

    if (dispersion <= 0.0) {
        return content.eval(uv);
    }

    float2 spread = d * dir * (dispersion * centered.x * centered.y /
        max(halfSize.x * halfSize.y, 1e-3));
    half4 color = half4(0.0);
    half4 s0 = content.eval(uv + spread);
    color.r += s0.r / 3.5; color.a += s0.a / 7.0;
    half4 s1 = content.eval(uv + spread * (2.0 / 3.0));
    color.r += s1.r / 3.5; color.g += s1.g / 7.0; color.a += s1.a / 7.0;
    half4 s2 = content.eval(uv + spread * (1.0 / 3.0));
    color.r += s2.r / 3.5; color.g += s2.g / 3.5; color.a += s2.a / 7.0;
    half4 s3 = content.eval(uv);
    color.g += s3.g / 3.5; color.a += s3.a / 7.0;
    half4 s4 = content.eval(uv - spread * (1.0 / 3.0));
    color.g += s4.g / 3.5; color.b += s4.b / 3.0; color.a += s4.a / 7.0;
    half4 s5 = content.eval(uv - spread * (2.0 / 3.0));
    color.b += s5.b / 3.0; color.a += s5.a / 7.0;
    half4 s6 = content.eval(uv - spread);
    color.r += s6.r / 7.0; color.b += s6.b / 3.0; color.a += s6.a / 7.0;
    return color;
}
"""

/** 胶囊几何按尺寸缓存，避免每帧重建（与 Pexiov 的 LensCapCache 同款，容量 4）。 */
private object LensCapCache {
    private const val MAX_ENTRIES = 4
    private val widths = FloatArray(MAX_ENTRIES)
    private val heights = FloatArray(MAX_ENTRIES)
    private val values = arrayOfNulls<G2CapsuleGeometry>(MAX_ENTRIES)
    private var count = 0
    private var cursor = 0
    private var hint = -1

    fun of(width: Float, height: Float): G2CapsuleGeometry {
        val last = hint
        if (last >= 0 && widths[last] == width && heights[last] == height) return values[last]!!
        for (i in 0 until count) {
            if (widths[i] == width && heights[i] == height) {
                hint = i
                return values[i]!!
            }
        }
        val geometry = G2CapsuleField.of(width, height)
        val slot = if (count < MAX_ENTRIES) count++ else (cursor++ % MAX_ENTRIES)
        widths[slot] = width
        heights[slot] = height
        values[slot] = geometry
        hint = slot
        return geometry
    }
}

/**
 * 往效果链里挂一次透镜折射。
 *
 * @param heightPx 折射带宽度（px），0 时整个面板原样输出。
 * @param amountPx 边缘最大位移（px），调用方给正值即可，内部取负号（向内推）。
 * @param dispersion 色散强度，0 关。
 */
internal fun GlassEffectScope.xunjiLiquidLens(
    key: String,
    heightPx: Float,
    amountPx: Float,
    dispersion: Float,
) {
    if (heightPx <= 0f && amountPx <= 0f) return
    runtimeShaderEffect(
        key = key,
        shaderString = LIQUID_LENS_SHADER,
        uniformShaderName = "content",
    ) {
        val cap = LensCapCache.of(size.width, size.height)
        setFloatUniform("size", size.width, size.height)
        setFloatUniform("uCapEdge", cap.edgeUniform)
        setFloatUniform("uCapR", cap.radiusUniform)
        setFloatUniform("uCapBez", cap.bezierUniform)
        setFloatUniform("uCapA", cap.arcStartUniform)
        setFloatUniform("refractionHeight", heightPx)
        setFloatUniform("refractionAmount", -amountPx)
        setFloatUniform("depthEffect", 1f)
        setFloatUniform("dispersion", dispersion)
    }
}
