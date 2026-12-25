package com.focusbrick.ui.common

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focusbrick.ui.theme.*
import com.focusbrick.util.PinUtil
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin

/** Ambient midnight background with a soft indigo bloom at the top and a whisper of gold below. */
@Composable
fun QuietBackground(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(InkBg)
            .drawBehind {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            PeriwinkleGlow.copy(alpha = 0.18f),
                            PeriwinkleGlow.copy(alpha = 0.06f),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.52f, -size.height * 0.06f),
                        radius = size.width * 1.15f,
                    )
                )
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(Gold.copy(alpha = 0.055f), Color.Transparent),
                        center = Offset(size.width * 0.95f, size.height * 0.92f),
                        radius = size.width * 0.85f,
                    )
                )
            },
        content = content,
    )
}

/** Frosted translucent card with a hairline edge and an optional luminous accent. */
@Composable
fun QuietCard(
    modifier: Modifier = Modifier,
    accent: Color? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(24.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Frost.copy(alpha = 0.80f))
            .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.045f), Color.Transparent)))
            .then(
                if (accent != null) Modifier.drawBehind {
                    drawRect(Brush.horizontalGradient(listOf(accent.copy(alpha = 0.22f), Color.Transparent)), size = androidx.compose.ui.geometry.Size(size.width, 3.dp.toPx()))
                } else Modifier
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(BorderStroke(1.dp, Hairline), shape)
                .padding(20.dp),
            content = content,
        )
    }
}

@Composable
fun SectionTitle(title: String, badge: String? = null, action: @Composable (() -> Unit)? = null) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(title.uppercase(), style = MaterialTheme.typography.labelMedium, color = Muted)
        if (badge != null) {
            Spacer(Modifier.width(8.dp))
            Surface(shape = RoundedCornerShape(999.dp), color = FrostHi, border = BorderStroke(1.dp, Hairline)) {
                Text(badge, modifier = Modifier.padding(horizontal = 9.dp, vertical = 2.dp), style = MaterialTheme.typography.labelSmall, color = Periwinkle)
            }
        }
        if (action != null) {
            Spacer(Modifier.weight(1f))
            action()
        }
    }
}

@Composable
fun CoinPill(balance: Int) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = GoldSoft,
        border = BorderStroke(1.dp, Gold.copy(alpha = 0.28f)),
    ) {
        Row(
            Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CoinGlyph(size = 16.dp)
            Spacer(Modifier.width(7.dp))
            Text("$balance", style = MaterialTheme.typography.titleMedium, color = Gold)
        }
    }
}

/** Minimal drawn coin — consistent across screens, no emoji rendering differences. */
@Composable
fun CoinGlyph(size: androidx.compose.ui.unit.Dp = 16.dp, color: Color = Gold) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(color.copy(alpha = 0.20f))
            .border(1.dp, color, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(size * 0.36f)
                .background(color, CircleShape)
        )
    }
}

@Composable
fun ModePill(text: String, color: Color = Periwinkle, dot: Boolean = true) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = color.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.24f)),
    ) {
        Row(
            Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (dot) {
                Box(Modifier.size(5.dp).clip(CircleShape).background(color))
                Spacer(Modifier.width(7.dp))
            }
            Text(text.uppercase(), style = MaterialTheme.typography.labelSmall, color = color)
        }
    }
}

@Composable
fun QuietButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    primary: Boolean = true,
    accent: Color = Gold,
    icon: @Composable (() -> Unit)? = null
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.965f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 420f),
        label = "buttonScale",
    )
    val shape = RoundedCornerShape(999.dp)
    val bg = if (primary) accent else FrostHi.copy(alpha = 0.9f)
    val fg = if (primary) InkDeep else Cream

    Box(
        modifier = modifier
            .height(54.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .then(
                if (primary) Modifier.drawBehind {
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(accent.copy(alpha = 0.28f), Color.Transparent),
                            center = Offset(size.width / 2, size.height),
                            radius = size.width * 0.8f,
                        )
                    )
                } else Modifier
            ),
    ) {
        Button(
            onClick = onClick,
            enabled = enabled,
            modifier = Modifier.fillMaxSize().padding(vertical = 3.dp),
            shape = shape,
            interactionSource = interaction,
            colors = ButtonDefaults.buttonColors(
                containerColor = bg,
                contentColor = fg,
                disabledContainerColor = FrostHi.copy(alpha = 0.5f),
                disabledContentColor = Dim,
            ),
            border = if (primary) null else BorderStroke(1.dp, Hairline),
            contentPadding = PaddingValues(horizontal = 20.dp),
        ) {
            if (icon != null) {
                icon()
                Spacer(Modifier.width(9.dp))
            }
            Text(text, style = MaterialTheme.typography.titleMedium, maxLines = 1)
        }
    }
}

@Composable
fun StatTile(label: String, value: String, modifier: Modifier = Modifier, accent: Color = Gold) {
    QuietCard(modifier = modifier) {
        Text(value, style = MaterialTheme.typography.displaySmall, color = accent)
        Spacer(Modifier.height(4.dp))
        Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, color = Muted)
    }
}

@Composable
fun quietFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = Cream,
    unfocusedTextColor = Cream,
    focusedBorderColor = Periwinkle.copy(alpha = 0.7f),
    unfocusedBorderColor = HairlineSolid,
    focusedLabelColor = Periwinkle,
    unfocusedLabelColor = Muted,
    cursorColor = Gold,
    focusedContainerColor = Frost.copy(alpha = 0.7f),
    unfocusedContainerColor = Frost.copy(alpha = 0.5f),
)

@Composable
fun PinDialog(
    title: String = "Enter PIN",
    pinHash: String,
    onDismiss: () -> Unit,
    onSuccess: () -> Unit
) {
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = FrostHi,
        titleContentColor = Cream,
        textContentColor = Cream,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = {
            Column {
                OutlinedTextField(
                    value = pin,
                    onValueChange = { if (it.length <= 8 && it.all { c -> c.isDigit() }) pin = it },
                    label = { Text("PIN") },
                    singleLine = true,
                    colors = quietFieldColors(),
                )
                if (error != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(error!!, color = Rose, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (PinUtil.matches(pin, pinHash)) onSuccess() else error = "Wrong PIN"
            }) { Text("Unlock", color = Gold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = Muted) } }
    )
}

/** Small celebratory gold particle burst + floating "+N" shown on habit completion. */
@Composable
fun CoinBurstOverlay(trigger: Int, amount: Int, modifier: Modifier = Modifier) {
    if (trigger == 0) return
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(trigger) {
        visible = true
        delay(950)
        visible = false
    }
    val progress by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(900, easing = FastOutSlowInEasing),
        label = "coinBurst",
    )
    if (progress <= 0f || progress >= 1f) return

    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val alpha = (1f - progress).coerceIn(0f, 1f)
        repeat(9) { i ->
            val angle = (i * 40).toDouble() * Math.PI / 180.0
            val dist = 26 + 96 * progress
            Box(
                modifier = Modifier
                    .offset(
                        x = (cos(angle) * dist).dp,
                        y = (sin(angle) * dist - 28 * progress).dp,
                    )
                    .size(9.dp)
                    .graphicsLayer { this.alpha = alpha }
                    .clip(CircleShape)
                    .background(Gold.copy(alpha = 0.9f))
            )
        }
        Text(
            "+$amount",
            modifier = Modifier
                .graphicsLayer {
                    translationY = -54 * progress
                    this.alpha = alpha
                    scaleX = 0.85f + 0.35f * progress
                    scaleY = 0.85f + 0.35f * progress
                },
            style = MaterialTheme.typography.displaySmall,
            color = Gold,
        )
    }
}

@Composable
fun AppIconWell(packageName: String, label: String, size: androidx.compose.ui.unit.Dp = 46.dp) {
    val ctx = LocalContext.current
    val icon: Drawable? = remember(packageName) {
        try { ctx.packageManager.getApplicationIcon(packageName) } catch (_: Throwable) { null }
    }
    Surface(
        shape = CircleShape,
        color = FrostHi.copy(alpha = 0.9f),
        border = BorderStroke(1.dp, Hairline),
    ) {
        Box(Modifier.size(size), contentAlignment = Alignment.Center) {
            if (icon != null) {
                val bmp = remember(icon) {
                    val w = if (icon.intrinsicWidth > 0) icon.intrinsicWidth else 96
                    val h = if (icon.intrinsicHeight > 0) icon.intrinsicHeight else 96
                    val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                    val c = Canvas(b)
                    icon.setBounds(0, 0, c.width, c.height)
                    icon.draw(c)
                    b
                }
                Image(
                    BitmapPainter(bmp.asImageBitmap()),
                    contentDescription = label,
                    modifier = Modifier.size(size * 0.62f),
                )
            } else {
                Text(label.take(1).uppercase(), style = MaterialTheme.typography.titleLarge, color = Gold)
            }
        }
    }
}
