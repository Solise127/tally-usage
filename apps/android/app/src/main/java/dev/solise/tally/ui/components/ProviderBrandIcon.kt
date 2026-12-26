package dev.solise.tally.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.solise.tally.R
import dev.solise.tally.data.ToolCatalog
import dev.solise.tally.ui.theme.LocalTallyPalette
import java.util.Locale

data class BrandIconSpec(
    @DrawableRes val resId: Int,
    val monochrome: Boolean = false,
)

object BrandIconRegistry {
    fun resolve(provider: String): BrandIconSpec? {
        val key = normalizeKey(provider)
        return when (key) {
            "claude" -> BrandIconSpec(R.drawable.ic_brand_claude, monochrome = false)
            "codex" -> BrandIconSpec(R.drawable.ic_brand_codex, monochrome = false)
            "antigravity" -> BrandIconSpec(R.drawable.ic_brand_antigravity, monochrome = false)
            "deepseek" -> BrandIconSpec(R.drawable.ic_brand_deepseek, monochrome = false)
            "cursor" -> BrandIconSpec(R.drawable.ic_brand_cursor, monochrome = true)
            "copilot" -> BrandIconSpec(R.drawable.ic_brand_copilot, monochrome = false)
            "gemini" -> BrandIconSpec(R.drawable.ic_brand_gemini, monochrome = false)
            "gemini-cli" -> BrandIconSpec(R.drawable.ic_brand_gemini_cli, monochrome = false)
            "trae" -> BrandIconSpec(R.drawable.ic_brand_trae, monochrome = false)
            "qoder" -> BrandIconSpec(R.drawable.ic_brand_qoder, monochrome = false)
            "minimax" -> BrandIconSpec(R.drawable.ic_brand_minimax, monochrome = false)
            "codebuddy" -> BrandIconSpec(R.drawable.ic_brand_codebuddy, monochrome = false)
            "workbuddy" -> BrandIconSpec(R.drawable.ic_brand_workbuddy, monochrome = false)
            "kimi" -> BrandIconSpec(R.drawable.ic_brand_kimi, monochrome = true)
            "opencode" -> BrandIconSpec(R.drawable.ic_brand_opencode, monochrome = true)
            "grok" -> BrandIconSpec(R.drawable.ic_brand_grok, monochrome = true)
            "zcode" -> BrandIconSpec(R.drawable.ic_brand_zcode, monochrome = true)
            "pi" -> BrandIconSpec(R.drawable.ic_brand_pi, monochrome = true)
            "mimo" -> BrandIconSpec(R.drawable.ic_brand_mimo, monochrome = true)
            "qwen" -> BrandIconSpec(R.drawable.ic_brand_qwen, monochrome = false)
            "roocode" -> BrandIconSpec(R.drawable.ic_brand_roocode, monochrome = true)
            "cline" -> BrandIconSpec(R.drawable.ic_brand_cline, monochrome = true)
            "kiro" -> BrandIconSpec(R.drawable.ic_brand_kiro, monochrome = false)
            "amp" -> BrandIconSpec(R.drawable.ic_brand_amp, monochrome = false)
            "openclaw" -> BrandIconSpec(R.drawable.ic_brand_openclaw, monochrome = false)
            "autoclaw" -> BrandIconSpec(R.drawable.ic_brand_autoclaw, monochrome = false)
            "windsurf" -> BrandIconSpec(R.drawable.ic_brand_windsurf, monochrome = true)
            "goose" -> BrandIconSpec(R.drawable.ic_brand_goose, monochrome = true)
            "hermes" -> BrandIconSpec(R.drawable.ic_brand_hermes, monochrome = true)
            "deveco" -> BrandIconSpec(R.drawable.ic_brand_deveco, monochrome = false)
            "kilo" -> BrandIconSpec(R.drawable.ic_brand_kilo, monochrome = false)
            "omp" -> BrandIconSpec(R.drawable.ic_brand_omp, monochrome = false)
            "wps-comate" -> BrandIconSpec(R.drawable.ic_brand_wps_comate, monochrome = false)
            "volcengine" -> BrandIconSpec(R.drawable.ic_brand_volcengine, monochrome = false)
            "devin" -> BrandIconSpec(R.drawable.ic_brand_devin, monochrome = false)
            "kinetaios" -> BrandIconSpec(R.drawable.ic_brand_kinetaios, monochrome = false)
            "command-code" -> BrandIconSpec(R.drawable.ic_brand_command_code, monochrome = true)
            "t3code" -> BrandIconSpec(R.drawable.ic_brand_t3code, monochrome = true)
            "zed" -> BrandIconSpec(R.drawable.ic_brand_zed, monochrome = true)
            "warp" -> BrandIconSpec(R.drawable.ic_brand_warp, monochrome = true)
            "droid" -> BrandIconSpec(R.drawable.ic_brand_droid, monochrome = true)
            else -> null
        }
    }

    private fun normalizeKey(raw: String): String {
        val k = raw.trim().lowercase(Locale.ROOT).replace(Regex("[\\s_]+"), "-")
        return when {
            k == "claude" || k == "claude-code" || k.startsWith("claude-") -> "claude"
            k == "codex" || k.startsWith("codex-") || k == "openai-codex" -> "codex"
            k.startsWith("antigravity") -> "antigravity"
            k == "dsh" || k == "deepseek" || k == "harness" || k.startsWith("deepseek") || k.startsWith("dsh-") -> "deepseek"
            k == "cursor" || k.startsWith("cursor-") -> "cursor"
            k == "copilot" || k == "github-copilot" || k.startsWith("copilot-") -> "copilot"
            k == "gemini-cli" || k.startsWith("gemini-cli") -> "gemini-cli"
            k == "gemini" || k.startsWith("gemini-") -> "gemini"
            k.startsWith("trae") -> "trae"
            k.startsWith("qoder") -> "qoder"
            k == "mcode" || k.startsWith("minimax") -> "minimax"
            k.startsWith("codebuddy") || k == "code-buddy" -> "codebuddy"
            k.startsWith("workbuddy") -> "workbuddy"
            k.startsWith("kimi") -> "kimi"
            k.startsWith("opencode") || k == "open-code" -> "opencode"
            k.startsWith("grok") -> "grok"
            k.startsWith("zcode") || k == "zai" -> "zcode"
            k == "pi" || k.startsWith("pi-") || k == "pidesktop" -> "pi"
            k.startsWith("mimo") || k.startsWith("xiaomi") -> "mimo"
            k.startsWith("qwen") -> "qwen"
            k.startsWith("roocode") || k.startsWith("roo-") -> "roocode"
            k.startsWith("cline") -> "cline"
            k.startsWith("kiro") -> "kiro"
            k.startsWith("amp") -> "amp"
            k.startsWith("openclaw") || k == "open-claw" -> "openclaw"
            k.startsWith("autoclaw") || k == "auto-claw" -> "autoclaw"
            k.startsWith("windsurf") -> "windsurf"
            k.startsWith("goose") -> "goose"
            k.startsWith("hermes") -> "hermes"
            k.startsWith("deveco") -> "deveco"
            k.startsWith("kilo") -> "kilo"
            k.startsWith("omp") || k == "oh-my-pi" -> "omp"
            k.startsWith("wps-comate") || k.startsWith("wpscomate") -> "wps-comate"
            k.startsWith("volcengine") -> "volcengine"
            k.startsWith("devin") -> "devin"
            k.startsWith("kinetaios") -> "kinetaios"
            k.startsWith("command-code") || k.startsWith("commandcode") -> "command-code"
            k == "t3code" || k == "t3-code" || k == "t3" -> "t3code"
            k.startsWith("zed") -> "zed"
            k.startsWith("warp") -> "warp"
            k.startsWith("droid") || k.startsWith("factory") -> "droid"
            else -> k
        }
    }

    /** Load a crisp bitmap for Canvas / PNG receipt export, applying monochrome tint when needed. */
    fun loadReceiptBitmap(
        context: Context,
        provider: String,
        targetPx: Int,
        tintColorInt: Int,
    ): Bitmap? {
        val spec = resolve(provider) ?: return null
        val src = BitmapFactory.decodeResource(context.resources, spec.resId) ?: return null
        val scaled = Bitmap.createScaledBitmap(src, targetPx, targetPx, true)
        if (src !== scaled) src.recycle()
        if (!spec.monochrome) return scaled

        val tinted = Bitmap.createBitmap(targetPx, targetPx, Bitmap.Config.ARGB_8888)
        val c = Canvas(tinted)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = PorterDuffColorFilter(tintColorInt, PorterDuff.Mode.SRC_IN)
        }
        c.drawBitmap(scaled, 0f, 0f, paint)
        scaled.recycle()
        return tinted
    }
}

/** Official provider / subscription brand mark matching Windows ProviderIcon & SubscriptionBrandIcon. */
@Composable
fun ProviderBrandIcon(
    provider: String,
    modifier: Modifier = Modifier,
    size: Dp = 18.dp,
    monoTint: Color? = null,
) {
    val palette = LocalTallyPalette.current
    val spec = BrandIconRegistry.resolve(provider)
    if (spec != null) {
        val tint = if (spec.monochrome) (monoTint ?: palette.textPrimary) else null
        Image(
            painter = painterResource(id = spec.resId),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            colorFilter = tint?.let { ColorFilter.tint(it) },
            modifier = modifier.size(size),
        )
    } else {
        Box(
            modifier = modifier
                .size(size * 0.55f)
                .clip(CircleShape)
                .background(Color(ToolCatalog.colorFor(provider))),
        )
    }
}
