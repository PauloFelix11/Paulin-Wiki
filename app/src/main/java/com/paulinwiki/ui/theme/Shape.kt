package com.paulinwiki.ui.theme

import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/** Cantos chanfrados, como as molduras de fliperama. */
val WikiShapes = Shapes(
    extraSmall = CutCornerShape(4.dp),
    small = CutCornerShape(6.dp),
    medium = CutCornerShape(10.dp),
    large = CutCornerShape(14.dp),
    extraLarge = CutCornerShape(18.dp),
)

/** Botões: o Material usa pílula fixa, então a forma é passada aqui. */
val ButtonShape = CutCornerShape(8.dp)
