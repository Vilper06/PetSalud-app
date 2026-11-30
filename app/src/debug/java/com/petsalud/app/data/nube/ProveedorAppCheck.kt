package com.petsalud.app.data.nube

import com.google.firebase.appcheck.AppCheckProviderFactory
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory

/**
 * App Check en depuración: Firebase escribe en Logcat (etiqueta DebugAppCheckProvider) un token que el
 * usuario registra en la consola. Es secreto: no se guarda en el código ni en archivos del repositorio.
 */
fun proveedorAppCheck(): AppCheckProviderFactory = DebugAppCheckProviderFactory.getInstance()
