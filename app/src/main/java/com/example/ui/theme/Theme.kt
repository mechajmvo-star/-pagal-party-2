package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val PartyColorScheme = darkColorScheme(
    primary = PartyYellow,
    onPrimary = PartyNavy,
    primaryContainer = PartyOrange,
    onPrimaryContainer = Color.White,
    secondary = PartyCyan,
    onSecondary = PartyNavy,
    secondaryContainer = PartyPurple,
    onSecondaryContainer = Color.White,
    tertiary = PartyPink,
    onTertiary = Color.White,
    background = PartyNavy,
    onBackground = PartyCream,
    surface = PartyNavyLight,
    onSurface = PartyCream,
    surfaceVariant = Color(0xFF342A7A),
    onSurfaceVariant = Color(0xFFDAD5FF),
    error = PartyRed,
    onError = Color.White
)

private val PartyShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(34.dp)
)

@Composable
fun PagalPartyTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = PartyColorScheme,
        typography = Typography,
        shapes = PartyShapes,
        content = content
    )
}
