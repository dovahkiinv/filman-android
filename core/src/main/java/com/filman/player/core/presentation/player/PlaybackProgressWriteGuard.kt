package com.filman.player.core.presentation.player

/**
 * Chroni zapisany w API postep przed skasowaniem.
 *
 * Uzytkownik moze recznie wznowic odtwarzanie od poczatku ("Odtwórz od nowa").
 * Takie wznowienie ma nadpisac biezaca pozycje odtwarzania, ale nie moze
 * skasowac postepu zapisowanego w API - dopoki uzytkownik nie przekroczy
 * poprzednio zapisanej pozycji, zapis postepu jest wstrzymany.
 *
 * Po przekroczeniu zapisanej pozycji ochrona jest zdejmowana i zapis dziala
 * normalnie (uzytkownik ogladal od nowa i jego nowy postep zapisuje sie w API).
 */
internal class PlaybackProgressWriteGuard {

    private val protectedPositions = mutableMapOf<String, Int>()

    /**
     * Chroni zapisana pozycje (w sekundach) danego materialu.
     * Pozycje <= 0 nie chronimy - nie ma czego chronic.
     */
    fun protect(mediaId: String, savedPositionSeconds: Int) {
        if (savedPositionSeconds <= 0) return
        val current = protectedPositions[mediaId] ?: 0
        if (savedPositionSeconds > current) {
            protectedPositions[mediaId] = savedPositionSeconds
        }
    }

    /**
     * Czy pozycja moze zostac zapisana w API.
     *
     * Ochrona jest zdejmowana dopiero po *przekroczeniu* zapisanej pozycji
     * (`>` a nie `>=`). Po restarcie `seekTo(0)` wykonuje sie asynchronicznie,
     * wiec odczytana pozycja chwile po restarcie moze jeszcze wynosc stara
     * wartosc - przy `>=` ochrona zostalaby zdjeta i zapis skasowalby
     * zapisany w API postep.
     */
    fun allowsWrite(mediaId: String, positionSeconds: Int): Boolean {
        val protectedPosition = protectedPositions[mediaId] ?: return true
        if (positionSeconds <= protectedPosition) {
            return false
        }

        // Uzytkownik przekroczyl zapisana pozycje - ochrona nie jest juz potrzebna.
        protectedPositions.remove(mediaId)
        return true
    }

    fun isProtected(mediaId: String): Boolean = protectedPositions.containsKey(mediaId)

    fun release(mediaId: String) {
        protectedPositions.remove(mediaId)
    }

    fun clear() {
        protectedPositions.clear()
    }
}
