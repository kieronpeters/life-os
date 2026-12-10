package com.lifeos.hub.sync.backup

import com.google.common.truth.Truth.assertThat
import org.junit.Assert.assertThrows
import org.junit.Test

class BackupCryptoTest {

    private val payload = """{"tasks":[{"title":"Review project update"}],"format":"lifeos-backup"}"""

    @Test
    fun encryptedPayloadRoundTrips() {
        val bytes = payload.toByteArray(Charsets.UTF_8)
        val encrypted = BackupCrypto.encrypt(bytes, "correct horse battery staple")

        assertThat(BackupCrypto.isEncrypted(encrypted)).isTrue()
        assertThat(encrypted.size).isGreaterThan(bytes.size)
        assertThat(String(BackupCrypto.decrypt(encrypted, "correct horse battery staple"), Charsets.UTF_8))
            .isEqualTo(payload)
    }

    @Test
    fun plainTextIsNotMistakenForCiphertext() {
        assertThat(BackupCrypto.isEncrypted(payload.toByteArray())).isFalse()
    }

    @Test
    fun wrongPassphraseFailsAuthentication() {
        val encrypted = BackupCrypto.encrypt(payload.toByteArray(), "right-passphrase")
        assertThrows(Exception::class.java) {
            BackupCrypto.decrypt(encrypted, "wrong-passphrase")
        }
    }

    @Test
    fun tamperedCiphertextFails() {
        val encrypted = BackupCrypto.encrypt(payload.toByteArray(), "passphrase")
        encrypted[encrypted.lastIndex] = (encrypted.last().toInt() xor 0x01).toByte()
        assertThrows(Exception::class.java) {
            BackupCrypto.decrypt(encrypted, "passphrase")
        }
    }

    @Test
    fun encryptionUsesAFreshSaltAndIvEveryTime() {
        val first = BackupCrypto.encrypt(payload.toByteArray(), "passphrase")
        val second = BackupCrypto.encrypt(payload.toByteArray(), "passphrase")
        assertThat(first).isNotEqualTo(second)
        assertThat(String(BackupCrypto.decrypt(second, "passphrase"), Charsets.UTF_8)).isEqualTo(payload)
    }

    @Test
    fun emptyPassphraseIsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            BackupCrypto.encrypt(payload.toByteArray(), "")
        }
        val encrypted = BackupCrypto.encrypt(payload.toByteArray(), "passphrase")
        assertThrows(IllegalArgumentException::class.java) {
            BackupCrypto.decrypt(encrypted, "")
        }
    }

    @Test
    fun truncatedCiphertextIsRejected() {
        val encrypted = BackupCrypto.encrypt(payload.toByteArray(), "passphrase")
        val truncated = encrypted.copyOfRange(0, 10)
        assertThrows(Exception::class.java) {
            BackupCrypto.decrypt(truncated, "passphrase")
        }
    }
}
