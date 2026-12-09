package io.github.ranjandas.halftone.ui.wallpaper

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import io.github.ranjandas.halftone.core.WallpaperPattern
import io.github.ranjandas.halftone.ui.theme.HalftoneColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Render the AGSL shader into a half-resolution hardware offscreen layer (960x540 on 1080p TVs,
 * 4x fewer fragment invocations) and composite upscaled with GPU bilinear filtering (#59).
 */
private const val AGSL_RENDER_SCALE = 0.5f

private const val HALFTONE_AGSL_SRC = """
uniform float2 uViewport;
uniform float4 uPaper;
uniform float4 uC1;
uniform float4 uC2;
uniform float4 uC3;
uniform float4 uC4;
uniform float4 uC5;
uniform float3 uBlob1;
uniform float3 uBlob2;
uniform float3 uBlob3;
uniform float3 uBlob4;
uniform float3 uBlob5;
uniform int uPattern;
uniform float uStep;
uniform float2 uRotCosSin;
uniform float uFallOffset;
uniform float uBlobOpacity;
uniform float uFibreOpacity;
uniform float uWarm;

float hash21(float2 p) {
    p = fract(p * float2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

float valueNoise(float2 p) {
    float2 i = floor(p);
    float2 f = fract(p);
    float2 u = f * f * (3.0 - 2.0 * f);
    float a = hash21(i);
    float b = hash21(i + float2(1.0, 0.0));
    float c = hash21(i + float2(0.0, 1.0));
    float d = hash21(i + float2(1.0, 1.0));
    return mix(mix(a, b, u.x), mix(c, d, u.x), u.y);
}

float4 blendBlob(float4 dst, float2 uv, float3 blob, float4 col, float blobOpacity) {
    float2 delta = uv - blob.xy;
    float outer = blob.z * 0.65 + 70.0;
    float d2 = dot(delta, delta);
    if (d2 >= outer * outer) {
        return dst;
    }
    float d = sqrt(d2);
    float inner = blob.z * 0.14;
    float radial = 1.0 - smoothstep(inner, outer, d);
    float alpha = clamp(radial * radial * (3.0 - 2.0 * radial), 0.0, 1.0) * blobOpacity;
    float3 outRgb = dst.rgb * (1.0 - alpha) + col.rgb * alpha;
    return float4(outRgb, 1.0);
}

float3 applySaturation(float3 rgb, float sat) {
    float luma = dot(rgb, float3(0.2126, 0.7152, 0.0722));
    return mix(float3(luma), rgb, sat);
}

float evalPatternMask(float2 uv) {
    if (uPattern == 6) {
        return 1.0; // NONE (Smooth)
    }
    if (uPattern == 5) {
        // RIPPLE: repeating-radial-gradient(circle at 42% 46%, #000 0 n*0.4, transparent n*0.4 n)
        float2 center = float2(1920.0 * 0.42, 1080.0 * 0.46);
        float dist = length(uv - center) - uFallOffset;
        float m = mod(dist, uStep);
        float band = uStep * 0.40;
        return 1.0 - smoothstep(band - 0.75, band + 0.75, m);
    }

    float2 centered = uv - float2(960.0, 540.0);
    float2 p = float2(
        centered.x * uRotCosSin.x - centered.y * uRotCosSin.y,
        centered.x * uRotCosSin.y + centered.y * uRotCosSin.x
    ) + float2(960.0, 540.0);
    p.y -= uFallOffset;

    if (uPattern == 0) {
        // DOTS: circle r = n*0.30..n*0.46 inside n x n tile
        float2 cell = mod(p, uStep) - float2(uStep * 0.5);
        float dist = length(cell);
        return 1.0 - smoothstep(uStep * 0.30, uStep * 0.46, dist);
    } else if (uPattern == 1) {
        // LINES: horizontal bands of height n*0.38 per n
        float m = mod(p.y, uStep);
        return 1.0 - smoothstep(uStep * 0.38 - 0.75, uStep * 0.38 + 0.75, m);
    } else if (uPattern == 2) {
        // HATCH: horizontal + vertical bands of width n*0.22 per n
        float my = mod(p.y, uStep);
        float mx = mod(p.x, uStep);
        float w = uStep * 0.22;
        float hy = 1.0 - smoothstep(w - 0.75, w + 0.75, my);
        float hx = 1.0 - smoothstep(w - 0.75, w + 0.75, mx);
        return max(hy, hx);
    } else if (uPattern == 3) {
        // DITHER: checkerboard of half-step cells
        float halfStep = max(2.0, floor(uStep * 0.5 + 0.5));
        float qx = floor(mod(p.x, halfStep * 2.0) / halfStep);
        float qy = floor(mod(p.y, halfStep * 2.0) / halfStep);
        return abs(qx - qy);
    } else {
        // STIPPLE: lightweight 1-octave value noise grain
        float scale = 5.6 / max(1.0, uStep);
        float n = valueNoise(p * scale * 0.35);
        return smoothstep(0.45, 0.58, n);
    }
}

half4 main(float2 fragCoord) {
    float2 uv = (fragCoord / max(uViewport, float2(1.0))) * float2(1920.0, 1080.0);

    // 1. Composite 5 drifting ink blooms over paper and apply CSS saturate(0.85)
    float4 inks = uPaper;
    inks = blendBlob(inks, uv, uBlob1, uC1, uBlobOpacity);
    inks = blendBlob(inks, uv, uBlob2, uC2, uBlobOpacity);
    inks = blendBlob(inks, uv, uBlob3, uC3, uBlobOpacity);
    inks = blendBlob(inks, uv, uBlob4, uC4, uBlobOpacity);
    inks = blendBlob(inks, uv, uBlob5, uC5, uBlobOpacity);
    float3 saturatedInks = clamp(applySaturation(inks.rgb, 0.85), 0.0, 1.0);

    // 2. Halftone screen mask over paper stock
    float mask = evalPatternMask(uv);
    float3 screened = mix(uPaper.rgb, saturatedInks, mask);

    // 3. Paper wash (#wash: radial ellipse 900x640 at 18% 26% + bottom 30% linear wash @ 0.8)
    float2 washDelta = (uv - float2(1920.0 * 0.18, 1080.0 * 0.26)) / float2(900.0, 640.0);
    float radialWash = clamp(1.0 - length(washDelta) / 0.70, 0.0, 1.0);
    float bottomWash = clamp((uv.y - 1080.0 * 0.70) / (1080.0 * 0.30), 0.0, 1.0);
    float washAlpha = clamp(max(radialWash, bottomWash) * 0.80, 0.0, 0.80);
    float3 washed = mix(screened, uPaper.rgb, washAlpha);

    // 4. Delicate paper tooth on patterned screens only; Smooth mode is grain-free
    float3 paperWithFibre = washed;
    if (uPattern != 6 && uFibreOpacity > 0.001) {
        float grain = hash21(floor(uv * 0.85));
        float3 fibreColor = mix(float3(0.92, 0.90, 0.87), float3(1.0), grain);
        paperWithFibre = mix(washed, washed * fibreColor, clamp(uFibreOpacity * 0.35, 0.0, 0.35));
    }

    // 5. Optional quiet-hours warm sepia + brightness(0.9) tint
    if (uWarm > 0.5) {
        float3 sepia = float3(
            dot(paperWithFibre, float3(0.393, 0.769, 0.189)),
            dot(paperWithFibre, float3(0.349, 0.686, 0.168)),
            dot(paperWithFibre, float3(0.272, 0.534, 0.131))
        );
        paperWithFibre = clamp(mix(paperWithFibre, sepia, 0.28) * 0.90, 0.0, 1.0);
    }

    return half4(half3(paperWithFibre), half(1.0));
}
"""

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
fun AgslWallpaperLayer(
    state: WallpaperState,
    palette: HalftoneColors,
    elapsedSecProvider: () -> Float,
    inkAlphaProvider: () -> Float = { 1f },
    modifier: Modifier = Modifier,
) {
    val shader = remember { RuntimeShader(HALFTONE_AGSL_SRC) }
    val brush = remember(shader) { ShaderBrush(shader) }

    Box(modifier = modifier.fillMaxSize()) {
        Canvas(
            modifier = Modifier
                .fillMaxSize(AGSL_RENDER_SCALE)
                .graphicsLayer {
                    compositingStrategy = CompositingStrategy.Offscreen
                    transformOrigin = TransformOrigin(0f, 0f)
                    scaleX = 1f / AGSL_RENDER_SCALE
                    scaleY = 1f / AGSL_RENDER_SCALE
                },
        ) {
            val t = elapsedSecProvider()
            val blobs = BlobAnimator.evaluateBlobs(t, state.motionMode)
            val fallOffset = BlobAnimator.evaluateFallOffset(t, state.fallMotion, state.motionMode)
            val inkAlpha = inkAlphaProvider().coerceIn(0f, 1f)
            val rotRad = -(state.rotationDeg * PI / 180.0).toFloat()

            shader.setFloatUniform("uViewport", size.width, size.height)
            shader.setFloatUniform("uPaper", palette.paper.red, palette.paper.green, palette.paper.blue, 1f)
            shader.setFloatUniform("uC1", palette.c1.red, palette.c1.green, palette.c1.blue, 1f)
            shader.setFloatUniform("uC2", palette.c2.red, palette.c2.green, palette.c2.blue, 1f)
            shader.setFloatUniform("uC3", palette.c3.red, palette.c3.green, palette.c3.blue, 1f)
            shader.setFloatUniform("uC4", palette.c4.red, palette.c4.green, palette.c4.blue, 1f)
            shader.setFloatUniform("uC5", palette.c5.red, palette.c5.green, palette.c5.blue, 1f)

            shader.setFloatUniform("uBlob1", blobs[0].centerX, blobs[0].centerY, blobs[0].radius)
            shader.setFloatUniform("uBlob2", blobs[1].centerX, blobs[1].centerY, blobs[1].radius)
            shader.setFloatUniform("uBlob3", blobs[2].centerX, blobs[2].centerY, blobs[2].radius)
            shader.setFloatUniform("uBlob4", blobs[3].centerX, blobs[3].centerY, blobs[3].radius)
            shader.setFloatUniform("uBlob5", blobs[4].centerX, blobs[4].centerY, blobs[4].radius)

            val patternIndex = when (state.pattern) {
                WallpaperPattern.DOTS -> 0
                WallpaperPattern.LINES -> 1
                WallpaperPattern.HATCH -> 2
                WallpaperPattern.DITHER -> 3
                WallpaperPattern.STIPPLE -> 4
                WallpaperPattern.RIPPLE -> 5
                WallpaperPattern.NONE, WallpaperPattern.WEATHER -> 6
            }
            shader.setIntUniform("uPattern", patternIndex)
            shader.setFloatUniform("uStep", state.stepPx)
            shader.setFloatUniform("uRotCosSin", cos(rotRad), sin(rotRad))
            shader.setFloatUniform("uFallOffset", fallOffset)
            shader.setFloatUniform("uBlobOpacity", palette.blobOpacity * inkAlpha)
            shader.setFloatUniform("uFibreOpacity", palette.fibreOpacity)
            shader.setFloatUniform("uWarm", if (state.warmNightTint) 1f else 0f)

            drawRect(
                brush = brush,
                size = size,
            )
        }
    }
}
