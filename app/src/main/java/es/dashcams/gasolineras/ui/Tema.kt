package es.dashcams.gasolineras.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import es.dashcams.gasolineras.R

/** Colores de la marca (los mismos que la web y la app Dashcams España) */
object Marca {
    val Amarillo = Color(0xFFF9BC03)
    val TextoSobreAmarillo = Color(0xFF1F2147)
    val Marino = Color(0xFF2E3170)
    val MarinoOscuro = Color(0xFF181B50)
    val MarinoNoche = Color(0xFF0D0E34)
    val Barato = Color(0xFF1B8A3A)
    val Medio = Color(0xFFD97A00)
    val Caro = Color(0xFFC8161D)
    val Restringido = Color(0xFF6B6F86)
    val Salida = Color(0xFF22A447)
}

/**
 * Colores de cada modo. El oscuro es el de la web dashcams.es (tema «escudo» en modo oscuro):
 * azul marino profundo con el amarillo como acento.
 */
@Immutable
data class Superficies(
    val fondo: Color, val tarjeta: Color, val texto: Color, val suave: Color, val borde: Color,
    /** Cabecera, botonera y barras de arriba */
    val cabecera: Color = Marca.MarinoOscuro,
    /** Botón o pestaña elegida, y su texto */
    val activo: Color = Marca.Marino, val sobreActivo: Color = Color.White,
    /** Iconos, bordes de lo seleccionado, gráficas y cargando */
    val detalle: Color = Marca.Marino,
)

private val CLARO = Superficies(Color(0xFFE8ECEF), Color(0xFFF7F9FA), Color(0xFF1D2730), Color(0xFF5B6670), Color(0xFFD5DBE0))

private val OSCURO = Superficies(
    fondo = Color(0xFF12132A), tarjeta = Color(0xFF1C1E3D), texto = Color(0xFFECEBF5), suave = Color(0xFFA9ABC8), borde = Color(0xFF33365E),
    cabecera = Color(0xFF0C0D22),
    activo = Color(0xFFFFD34D), sobreActivo = Marca.TextoSobreAmarillo,
    detalle = Color(0xFFB9BCF0),
)

val LocalSuperficies = staticCompositionLocalOf { CLARO }

val Barlow = FontFamily(
    Font(R.font.barlow_condensed_semibold, FontWeight.SemiBold),
    Font(R.font.barlow_condensed_bold, FontWeight.Bold),
)
val PublicSans = FontFamily(
    Font(R.font.public_sans_regular, FontWeight.Normal),
    Font(R.font.public_sans_semibold, FontWeight.SemiBold),
)

private val tipos = Typography().let { t ->
    Typography(
        headlineSmall = TextStyle(fontFamily = Barlow, fontWeight = FontWeight.Bold, fontSize = 26.sp, lineHeight = 30.sp),
        titleLarge = TextStyle(fontFamily = Barlow, fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 26.sp),
        titleMedium = TextStyle(fontFamily = Barlow, fontWeight = FontWeight.Bold, fontSize = 19.sp, lineHeight = 23.sp),
        titleSmall = TextStyle(fontFamily = Barlow, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 20.sp),
        bodyLarge = t.bodyLarge.copy(fontFamily = PublicSans),
        bodyMedium = t.bodyMedium.copy(fontFamily = PublicSans),
        bodySmall = t.bodySmall.copy(fontFamily = PublicSans),
        labelLarge = t.labelLarge.copy(fontFamily = PublicSans, fontWeight = FontWeight.SemiBold),
        labelMedium = t.labelMedium.copy(fontFamily = PublicSans, fontWeight = FontWeight.SemiBold),
        labelSmall = t.labelSmall.copy(fontFamily = PublicSans),
    )
}

@Composable
fun TemaGasolineras(oscuro: Boolean = isSystemInDarkTheme(), contenido: @Composable () -> Unit) {
    val sup = if (oscuro) OSCURO else CLARO
    val colores = if (oscuro) darkColorScheme(
        primary = Color(0xFFFFD34D), onPrimary = Marca.TextoSobreAmarillo,
        secondary = Color(0xFFB9BCF0), onSecondary = Marca.MarinoNoche,
        background = sup.fondo, onBackground = sup.texto,
        surface = sup.tarjeta, onSurface = sup.texto, onSurfaceVariant = sup.suave,
        surfaceVariant = Color(0xFF262850), outline = sup.borde,
        surfaceContainerLow = sup.fondo, surfaceContainer = sup.fondo, surfaceContainerHigh = sup.tarjeta,
        error = Color(0xFFFF8A80),
    ) else lightColorScheme(
        primary = Marca.Amarillo, onPrimary = Marca.TextoSobreAmarillo,
        secondary = Marca.Marino, onSecondary = Color.White,
        background = sup.fondo, onBackground = sup.texto,
        surface = sup.tarjeta, onSurface = sup.texto, onSurfaceVariant = sup.suave,
        surfaceVariant = Color(0xFFDDE3E8), outline = sup.borde,
        surfaceContainerLow = sup.fondo, surfaceContainer = sup.fondo, surfaceContainerHigh = sup.tarjeta,
        error = Marca.Caro,
    )
    androidx.compose.runtime.CompositionLocalProvider(LocalSuperficies provides sup) {
        MaterialTheme(colorScheme = colores, typography = tipos) {
            // Texto del color del modo también fuera de los paneles (Ajustes, Repostajes…)
            androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides sup.texto, content = contenido)
        }
    }
}
