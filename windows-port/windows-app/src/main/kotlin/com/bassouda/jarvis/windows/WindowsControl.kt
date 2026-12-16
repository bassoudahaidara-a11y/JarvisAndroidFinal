package com.bassouda.jarvis.windows

import java.awt.Desktop
import java.net.URI
import java.util.Locale

/**
 * Actions Windows limitées à une liste explicite.
 * Aucun texte dicté par l'utilisateur n'est exécuté comme commande PowerShell ou CMD.
 */
object WindowsControl {
    fun handle(raw: String): String? {
        if (!System.getProperty("os.name").startsWith("Windows", true)) {
            return null
        }
        val q = raw.trim().lowercase(Locale.ROOT)
        return try {
            when {
                Regex("^(jarvis[, ]*)?(ouvre|lance|démarre) (la )?calculatrice[.! ]*$").matches(q) -> {
                    ProcessBuilder("calc.exe").start()
                    "Calculatrice Windows ouverte."
                }
                Regex("^(jarvis[, ]*)?(ouvre|lance|démarre) (le )?(bloc[- ]notes|notepad)[.! ]*$").matches(q) -> {
                    ProcessBuilder("notepad.exe").start()
                    "Bloc-notes ouvert."
                }
                Regex("^(jarvis[, ]*)?(ouvre|lance) (l'|le )?(explorateur|explorateur de fichiers)[.! ]*$").matches(q) -> {
                    ProcessBuilder("explorer.exe").start()
                    "Explorateur de fichiers ouvert."
                }
                Regex("^(jarvis[, ]*)?(ouvre|lance) (le )?(gestionnaire des tâches|task manager)[.! ]*$").matches(q) -> {
                    ProcessBuilder("taskmgr.exe").start()
                    "Gestionnaire des tâches ouvert."
                }
                Regex("^(jarvis[, ]*)?(ouvre|lance) (le )?(navigateur|navigateur internet)[.! ]*$").matches(q) -> {
                    Desktop.getDesktop().browse(URI("https://www.google.com"))
                    "Navigateur par défaut ouvert."
                }
                else -> null
            }
        } catch (e: Exception) {
            "Impossible d'effectuer cette action Windows : " + (e.message ?: "erreur inconnue")
        }
    }
}
