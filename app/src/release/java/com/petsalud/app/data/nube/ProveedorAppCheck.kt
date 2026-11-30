package com.petsalud.app.data.nube

import com.google.firebase.appcheck.AppCheckProviderFactory
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory

/** App Check en la versión final: Play Integrity (hay que registrar la app y su SHA-256 en la consola). */
fun proveedorAppCheck(): AppCheckProviderFactory = PlayIntegrityAppCheckProviderFactory.getInstance()
