package com.paulinwiki.domain

import java.text.Normalizer

/** Texto sem acentos, minúsculo e sem espaços nas pontas: para comparar e buscar. */
fun String.folded(): String =
    Normalizer.normalize(this, Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "")
        .lowercase()
        .trim()
