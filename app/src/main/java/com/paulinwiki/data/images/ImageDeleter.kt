package com.paulinwiki.data.images

/** Apaga um arquivo de imagem pelo caminho relativo (ex.: "images/x.jpg"). */
fun interface ImageDeleter {
    fun delete(path: String)
}
