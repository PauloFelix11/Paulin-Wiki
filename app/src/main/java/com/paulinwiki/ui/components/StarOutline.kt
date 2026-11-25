package com.paulinwiki.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.materialIcon
import androidx.compose.material.icons.materialPath
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** Estrela vazada ("não favorito"); o pacote de ícones básico só tem a cheia. */
val Icons.Outlined.StarBorderWiki: ImageVector by lazy {
    materialIcon(name = "Outlined.StarBorderWiki") {
        materialPath {
            moveTo(22f, 9.24f); lineToRelative(-7.19f, -0.62f); lineTo(12f, 2f); lineTo(9.19f, 8.63f); lineTo(2f, 9.24f)
            lineToRelative(5.46f, 4.73f); lineTo(5.82f, 21f); lineTo(12f, 17.27f); lineTo(18.18f, 21f)
            lineToRelative(-1.63f, -7.03f); lineTo(22f, 9.24f); close()
            moveTo(12f, 15.4f); lineToRelative(-3.76f, 2.27f); lineToRelative(1f, -4.28f); lineToRelative(-3.32f, -2.88f)
            lineToRelative(4.38f, -0.38f); lineTo(12f, 6.1f); lineToRelative(1.71f, 4.04f); lineToRelative(4.38f, 0.38f)
            lineToRelative(-3.32f, 2.88f); lineToRelative(1f, 4.28f); lineTo(12f, 15.4f); close()
        }
    }
}

/** Patinha (pets); o pacote de ícones básico não tem. */
val PawIcon: ImageVector by lazy {
    ImageVector.Builder("Filled.PawWiki", 24.dp, 24.dp, 24f, 24f).addPath(
        pathData = addPathNodes(
            "M4.5,9.5m-2.5,0a2.5,2.5 0,1 1,5 0a2.5,2.5 0,1 1,-5 0" +
                "M9,5.5m-2.5,0a2.5,2.5 0,1 1,5 0a2.5,2.5 0,1 1,-5 0" +
                "M15,5.5m-2.5,0a2.5,2.5 0,1 1,5 0a2.5,2.5 0,1 1,-5 0" +
                "M19.5,9.5m-2.5,0a2.5,2.5 0,1 1,5 0a2.5,2.5 0,1 1,-5 0" +
                "M17.34,14.86c-0.87,-1.02 -1.6,-1.89 -2.48,-2.91 -0.46,-0.54 -1.05,-1.08 -1.75,-1.32 -0.11,-0.04 -0.22,-0.07 " +
                "-0.33,-0.09 -0.25,-0.04 -0.52,-0.04 -0.78,-0.04s-0.53,0 -0.79,0.05c-0.11,0.02 -0.22,0.05 -0.33,0.09 -0.7,0.24 " +
                "-1.28,0.78 -1.75,1.32 -0.87,1.02 -1.6,1.89 -2.48,2.91 -1.31,1.31 -2.92,2.76 -2.62,4.79 0.29,1.02 1.02,2.03 " +
                "2.33,2.32 0.73,0.15 3.06,-0.44 5.54,-0.44h0.18c2.48,0 4.81,0.58 5.54,0.44 1.31,-0.29 2.04,-1.31 2.33,-2.32 " +
                "0.31,-2.04 -1.3,-3.49 -2.61,-4.8z",
        ),
        fill = SolidColor(Color.Black),
    ).build()
}

/** Livro (Histórias). */
val BookIcon: ImageVector by lazy {
    ImageVector.Builder("Filled.BookWiki", 24.dp, 24.dp, 24f, 24f).addPath(
        pathData = addPathNodes("M18,2H6C4.9,2 4,2.9 4,4v16c0,1.1 0.9,2 2,2h12c1.1,0 2,-0.9 2,-2V4C20,2.9 19.1,2 18,2zM6,4h5v8l-2.5,-1.5L6,12V4z"),
        fill = SolidColor(Color.Black),
    ).build()
}
