package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.LocalIsDarkGlass

/**
 * Full-screen iOS 27 Liquid Glass aurora backdrop using compressed generated artwork
 * plus a soft translucent gradient scrim for effortless text legibility.
 */
@Composable
fun LiquidGlassBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val isDark = LocalIsDarkGlass.current
    Box(modifier = modifier.fillMaxSize()) {
        Image(
            painter = painterResource(
                id = if (isDark) R.drawable.img_glass_bg_dark else R.drawable.img_glass_bg_light
            ),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    if (isDark) {
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0x52040B1A),
                                Color(0x6E06142A),
                                Color(0x8A030916)
                            )
                        )
                    } else {
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0x47FFFFFF),
                                Color(0x5CEFF6FF),
                                Color(0x70F8FAFC)
                            )
                        )
                    }
                )
        )
        content()
    }
}

/**
 * Translucent iOS 27 Liquid Glass surface with luminous specular diagonal rim border.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    elevated: Boolean = false,
    tintOverride: Color? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val isDark = LocalIsDarkGlass.current
    val fill = tintOverride ?: when {
        isDark && elevated -> Color(0xA612294B)
        isDark -> Color(0x7A0C1F3B)
        elevated -> Color(0xCCFFFFFF)
        else -> Color(0xA8FFFFFF)
    }
    val rimColors = if (isDark) {
        listOf(
            Color(0x59FFFFFF),
            Color(0x1C7DD3FC),
            Color(0x0DFFFFFF),
            Color(0x385EEAD4)
        )
    } else {
        listOf(
            Color(0xFFFFFFFF),
            Color(0x88BAE6FD),
            Color(0x55FFFFFF),
            Color(0xAA99F6E4)
        )
    }
    Box(
        modifier = modifier
            .clip(shape)
            .background(fill, shape)
            .border(width = 1.dp, brush = Brush.linearGradient(rimColors), shape = shape),
        content = content
    )
}

@Composable
fun GlassPill(
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
    height: Dp = 48.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val isDark = LocalIsDarkGlass.current
    val fill = when {
        selected && isDark -> Color(0x991976A8)
        selected && !isDark -> Color(0xE60284C7)
        isDark -> Color(0x660F2442)
        else -> Color(0xB8FFFFFF)
    }
    val borderColors = if (selected) {
        listOf(Color(0xAAFFFFFF), Color(0x667DD3FC), Color(0x885EEAD4))
    } else if (isDark) {
        listOf(Color(0x40FFFFFF), Color(0x14FFFFFF))
    } else {
        listOf(Color(0xE6FFFFFF), Color(0x66BAE6FD))
    }
    val base = modifier
        .clip(CircleShape)
        .background(fill, CircleShape)
        .border(1.dp, Brush.linearGradient(borderColors), CircleShape)
        .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
        .height(height)
    Box(modifier = base, contentAlignment = Alignment.Center, content = content)
}

data class GlassNavDestination(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val testTag: String
)

/**
 * Floating iOS 27 Liquid Glass pill bottom navigation bar with explicit navigationBars inset padding.
 */
@Composable
fun LiquidGlassBottomBar(
    destinations: List<GlassNavDestination>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkGlass.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp),
            shape = RoundedCornerShape(34.dp),
            elevated = true,
            tintOverride = if (isDark) Color(0xBA0C1D36) else Color(0xDCFFFFFF)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                destinations.forEachIndexed { index, dest ->
                    val selected = index == selectedIndex
                    val scale by animateFloatAsState(
                        targetValue = if (selected) 1.04f else 1f,
                        animationSpec = spring(dampingRatio = 0.65f, stiffness = 420f),
                        label = "nav_scale"
                    )
                    val activePillColor = if (isDark) {
                        Color(0x5538BDF8)
                    } else {
                        Color(0x330284C7)
                    }
                    val contentColor = when {
                        selected && isDark -> Color(0xFFBAE6FD)
                        selected -> Color(0xFF0369A1)
                        isDark -> Color(0xB8CFE3FA)
                        else -> Color(0xFF334E68)
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .scale(scale)
                            .clip(RoundedCornerShape(28.dp))
                            .background(if (selected) activePillColor else Color.Transparent)
                            .then(
                                if (selected) {
                                    Modifier.border(
                                        1.dp,
                                        Brush.linearGradient(
                                            listOf(
                                                Color.White.copy(alpha = if (isDark) 0.36f else 0.75f),
                                                Color.Transparent
                                            )
                                        ),
                                        RoundedCornerShape(28.dp)
                                    )
                                } else Modifier
                            )
                            .clickable { onSelect(index) }
                            .testTag(dest.testTag)
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = dest.icon,
                                contentDescription = dest.label,
                                tint = contentColor,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = dest.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 11.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = contentColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
