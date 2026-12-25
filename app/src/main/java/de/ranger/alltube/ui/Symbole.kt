package de.ranger.alltube.ui

import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** Material-Symbole als Pfade (Apache 2.0); erspart die große Symbolbibliothek. */
enum class Symbol(private val pfad: String) {
    START("M10 20v-6h4v6h5v-8h3L12 3 2 12h3v8z"),
    SUCHE("M15.5 14h-.79l-.28-.27C15.41 12.59 16 11.11 16 9.5 16 5.91 13.09 3 9.5 3S3 5.91 3 9.5 5.91 16 9.5 16c1.61 0 3.09-.59 4.23-1.57l.27.28v.79l5 4.99L20.49 19l-4.99-5zm-6 0C7.01 14 5 11.99 5 9.5S7.01 5 9.5 5 14 7.01 14 9.5 11.99 14 9.5 14z"),
    OFFLINE("M19 9h-4V3H9v6H5l7 7 7-7zM5 18v2h14v-2H5z"),
    MUSIK("M12 3v10.55c-.59-.34-1.27-.55-2-.55-2.21 0-4 1.79-4 4s1.79 4 4 4 4-1.79 4-4V7h4V3h-6z"),
    LIVE("M12 9c-1.66 0-3 1.34-3 3s1.34 3 3 3 3-1.34 3-3-1.34-3-3-3zM7.76 7.76L6.34 6.34C4.9 7.79 4 9.79 4 12s.9 4.21 2.34 5.66l1.42-1.42C6.67 15.16 6 13.66 6 12s.67-3.16 1.76-4.24zM17.66 6.34l-1.42 1.42C17.33 8.84 18 10.34 18 12s-.67 3.16-1.76 4.24l1.42 1.42C19.1 16.21 20 14.21 20 12s-.9-4.21-2.34-5.66z"),
    GAMING("M21 6H3c-1.1 0-2 .9-2 2v8c0 1.1.9 2 2 2h18c1.1 0 2-.9 2-2V8c0-1.1-.9-2-2-2zm-10 7H8v3H6v-3H3v-2h3V8h2v3h3v2zm4.5 2c-.83 0-1.5-.67-1.5-1.5s.67-1.5 1.5-1.5 1.5.67 1.5 1.5-.67 1.5-1.5 1.5zm4-3c-.83 0-1.5-.67-1.5-1.5S18.67 9 19.5 9s1.5.67 1.5 1.5-.67 1.5-1.5 1.5z"),
    NACHRICHTEN("M4 4h16c1.1 0 2 .9 2 2v12c0 1.100-.9 2-2 2H4c-1.100 0-2-.9-2-2V6c0-1.100.9-2 2-2zm1 4v2h14V8H5zm0 4v5h6v-5H5zm8 0v2h6v-2h-6zm0 3v2h6v-2h-6z"),
    KONTO("M12 12c2.21 0 4-1.79 4-4s-1.79-4-4-4-4 1.79-4 4 1.79 4 4 4zm0 2c-2.67 0-8 1.34-8 4v2h16v-2c0-2.66-5.33-4-8-4z"),
    HILFE("M12 2C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.480 10-10S17.52 2 12 2zm1 17h-2v-2h2v2zm2.07-7.75l-.9.92C13.45 12.900 13 13.500 13 15h-2v-.5c0-1.100.45-2.100 1.170-2.830l1.240-1.260c.37-.36.590-.860.590-1.410 0-1.100-.9-2-2-2s-2 .9-2 2H8c0-2.210 1.790-4 4-4s4 1.790 4 4c0 .88-.36 1.680-.93 2.250z"),
    DIAGNOSE("M19 3H5c-1.100 0-2 .9-2 2v14c0 1.100.9 2 2 2h14c1.100 0 2-.9 2-2V5c0-1.100-.9-2-2-2zM9 17H7v-7h2v7zm4 0h-2V7h2v10zm4 0h-2v-4h2v4z"),
    MEHR("M3 18h18v-2H3v2zm0-5h18v-2H3v2zm0-7v2h18V6H3z"),
    MENU("M12 8c1.1 0 2-.9 2-2s-.9-2-2-2-2 .9-2 2 .9 2 2 2zm0 2c-1.1 0-2 .9-2 2s.9 2 2 2 2-.9 2-2-.9-2-2-2zm0 6c-1.1 0-2 .9-2 2s.9 2 2 2 2-.9 2-2-.9-2-2-2z"),
    ZURUECK("M20 11H7.83l5.59-5.59L12 4l-8 8 8 8 1.41-1.41L7.83 13H20v-2z"),
    SCHLIESSEN("M19 6.41L17.59 5 12 10.59 6.41 5 5 6.41 10.59 12 5 17.59 6.41 19 12 13.41 17.59 19 19 17.59 13.41 12z"),
    TEILEN("M18 16.08c-.76 0-1.44.3-1.96.77L8.91 12.7c.05-.23.09-.46.09-.7s-.04-.47-.09-.7l7.05-4.11c.54.5 1.25.81 2.04.81 1.66 0 3-1.34 3-3s-1.34-3-3-3-3 1.34-3 3c0 .24.04.47.09.7L8.04 9.81C7.5 9.31 6.79 9 6 9c-1.66 0-3 1.34-3 3s1.34 3 3 3c.79 0 1.5-.31 2.04-.81l7.12 4.16c-.05.21-.08.43-.08.65 0 1.61 1.31 2.92 2.92 2.92 1.61 0 2.92-1.31 2.92-2.92s-1.31-2.92-2.92-2.92z"),
    HAKEN("M9 16.17L4.83 12l-1.42 1.41L9 19 21 7l-1.41-1.41z"),
    LOESCHEN("M6 19c0 1.100.9 2 2 2h8c1.100 0 2-.9 2-2V7H6v12zM19 4h-3.500l-1-1h-5l-1 1H5v2h14V4z"),
    ZUKLAPPEN("M16.59 8.59L12 13.17 7.41 8.59 6 10l6 6 6-6z"),
    ERNEUT("M17.650 6.350C16.200 4.900 14.210 4 12 4c-4.420 0-7.990 3.580-7.990 8s3.570 8 7.990 8c3.730 0 6.840-2.550 7.730-6h-2.080c-.82 2.330-3.040 4-5.650 4-3.310 0-6-2.690-6-6s2.690-6 6-6c1.660 0 3.140.69 4.220 1.780L13 11h7V4l-2.350 2.350z"),
    ;

    val bild: ImageVector by lazy {
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).addPath(addPathNodes(pfad), fill = SolidColor(Color.Black)).build()
    }
}

/** [text] ist die Vorlesehilfe; null, wenn die Beschriftung daneben steht. */
@Composable
fun Symbolbild(symbol: Symbol, text: String?, modifier: Modifier = Modifier) = Icon(symbol.bild, text, modifier)
