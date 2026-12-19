package runee.`fun`.runeesync.ui.theme

import androidx.compose.ui.graphics.Color

// Palet runee.fun (branding/palette.md). Netral dulu, emas sebagai aksen.
// Nama identifier di bawah dipertahankan agar pemakaian di Theme.kt tidak berubah; nilainya mengikuti palet brand.

// Aksen brand (Primary / Success)
val GoogleBlue = Color(0xFF9A7412)   // Primary terang
val GoogleRed = Color(0xFFB3261E)    // Error terang
val GoogleYellow = Color(0xFFB26A00) // Waiting terang
val GoogleGreen = Color(0xFF2E7D32)  // Success terang

// Mode Terang
val LightBackground = Color(0xFFFFFFFF)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceVariant = Color(0xFFF3F2EE)
val LightOutline = Color(0xFFD6D3CB)
val LightText = Color(0xFF1C1B17)
val LightTextSecondary = Color(0xFF5E5B53)
val LightPrimaryContainer = Color(0xFFF3F2EE)
val LightOnPrimaryContainer = Color(0xFF9A7412)

// Mode Gelap
val DarkBackground = Color(0xFF141414)
val DarkSurface = Color(0xFF1F1F1F)
val DarkSurfaceVariant = Color(0xFF2A2A2A)
val DarkOutline = Color(0xFF4A4A4A)
val DarkText = Color(0xFFEDEBE6)
val DarkTextSecondary = Color(0xFFA8A49A)
val DarkPrimary = Color(0xFFE0C36A)
val DarkPrimaryContainer = Color(0xFF2A2A2A)
val DarkOnPrimaryContainer = Color(0xFFE0C36A)

// Identitas penyedia: Google Drive (emas, aksen Primary)
val DriveAccentLight = GoogleBlue
val DriveOnAccentLight = Color(0xFFFFFFFF)
val DriveContainerLight = LightPrimaryContainer
val DriveOnContainerLight = LightOnPrimaryContainer
val DriveCardSurfaceLight = LightSurface
val DriveBorderLight = LightOutline

val DriveAccentDark = DarkPrimary
val DriveOnAccentDark = Color(0xFF141414)
val DriveContainerDark = DarkPrimaryContainer
val DriveOnContainerDark = DarkOnPrimaryContainer
val DriveCardSurfaceDark = DarkSurface
val DriveBorderDark = DarkOutline

// Identitas penyedia: GitHub (hijau Success)
val GithubAccentLight = GoogleGreen
val GithubOnAccentLight = Color(0xFFFFFFFF)
val GithubContainerLight = LightSurfaceVariant
val GithubOnContainerLight = GoogleGreen
val GithubCardSurfaceLight = LightSurface
val GithubBorderLight = LightOutline

val GithubAccentDark = Color(0xFF81C784)
val GithubOnAccentDark = Color(0xFF141414)
val GithubContainerDark = DarkSurfaceVariant
val GithubOnContainerDark = Color(0xFF81C784)
val GithubCardSurfaceDark = DarkSurface
val GithubBorderDark = DarkOutline

// Status sinkronisasi
val SyncedLight = GoogleGreen
val SyncedDark = Color(0xFF81C784)
val PendingColor = GoogleYellow
val PendingDark = Color(0xFFFFB950)
val AlertLight = GoogleRed
val AlertDark = Color(0xFFF2B8B5)
