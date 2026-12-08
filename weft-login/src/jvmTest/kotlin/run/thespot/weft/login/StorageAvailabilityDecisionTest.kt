package run.thespot.weft.login

import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Locks down the pure decisions that the platform storage adapters share.
 *
 * Each table row is one expected answer, so a change in one branch shows up as the row's name in
 * the failure message instead of as a device-only surprise. The Android and iOS adapters turn their
 * own exceptions into [StorageReadOutcome] and [KeychainProbe]; those conversions need a device.
 */
class StorageAvailabilityDecisionTest {
    @Test
    fun decidesAvailabilityFromTheReadShape() {
        data class Row(
            val name: String,
            val fileExists: Boolean,
            val keyPresent: Boolean,
            val outcome: StorageReadOutcome,
            val expected: LoginStorageAvailability,
        )

        val rows = listOf(
            Row("fileAbsentKeyAbsentIsAvailable", false, false, StorageReadOutcome.Missing, LoginStorageAvailability.Available),
            Row("fileAbsentKeyPresentIsAvailable", false, true, StorageReadOutcome.Missing, LoginStorageAvailability.Available),
            Row("fileAbsentUnsupportedIsUnsupported", false, false, StorageReadOutcome.Unsupported, LoginStorageAvailability.Unsupported),
            Row("readyStoreIsAvailable", true, true, StorageReadOutcome.Ok, LoginStorageAvailability.Available),
            Row("shortFileIsAvailable", true, true, StorageReadOutcome.Empty, LoginStorageAvailability.Available),
            Row("shortFileWithoutKeyIsAvailable", true, false, StorageReadOutcome.Empty, LoginStorageAvailability.Available),
            Row("missingAliasIsLocked", true, false, StorageReadOutcome.KeyInvalidated, LoginStorageAvailability.Locked),
            Row("invalidatedKeyIsLocked", true, true, StorageReadOutcome.KeyInvalidated, LoginStorageAvailability.Locked),
            Row("lockedDeviceIsLocked", true, true, StorageReadOutcome.Locked, LoginStorageAvailability.Locked),
            Row("badGcmTagIsLocked", true, true, StorageReadOutcome.Corrupt, LoginStorageAvailability.Locked),
            Row("invalidJsonIsLocked", true, true, StorageReadOutcome.Corrupt, LoginStorageAvailability.Locked),
            Row("unavailableProviderIsUnsupported", true, true, StorageReadOutcome.Unsupported, LoginStorageAvailability.Unsupported),
        )

        rows.forEach { row ->
            assertEquals(
                row.expected,
                decideAvailability(row.fileExists, row.keyPresent, row.outcome),
                row.name,
            )
        }
    }

    @Test
    fun refusesWritesOnlyForAnUnreadableStoreThatStillHoldsData() {
        data class Row(val name: String, val outcome: StorageReadOutcome, val expected: StorageWritePolicy)

        val rows = listOf(
            Row("okStoreProceedsOnWrite", StorageReadOutcome.Ok, StorageWritePolicy.Proceed),
            Row("absentStoreProceedsOnWrite", StorageReadOutcome.Missing, StorageWritePolicy.Proceed),
            Row("emptyStoreProceedsOnWrite", StorageReadOutcome.Empty, StorageWritePolicy.Proceed),
            Row("corruptStoreProceedsOnWrite", StorageReadOutcome.Corrupt, StorageWritePolicy.Proceed),
            Row("invalidatedKeyProceedsOnWrite", StorageReadOutcome.KeyInvalidated, StorageWritePolicy.Proceed),
            Row("lockedStoreRefusesOnWrite", StorageReadOutcome.Locked, StorageWritePolicy.Refuse),
            Row("unavailableStoreRefusesOnWrite", StorageReadOutcome.Unsupported, StorageWritePolicy.Refuse),
        )

        rows.forEach { row ->
            assertEquals(row.expected, decideWritePolicy(row.outcome), row.name)
        }
    }

    @Test
    fun decidesKeychainAvailabilityFromTheProbeStatus() {
        data class Row(val name: String, val probe: KeychainProbe, val expected: LoginStorageAvailability)

        val rows = listOf(
            Row("keychainFoundIsAvailable", KeychainProbe.Found, LoginStorageAvailability.Available),
            Row("keychainNotFoundIsAvailable", KeychainProbe.NotFound, LoginStorageAvailability.Available),
            Row("keychainInteractionNotAllowedIsLocked", KeychainProbe.InteractionNotAllowed, LoginStorageAvailability.Locked),
            Row("keychainNotAvailableIsLocked", KeychainProbe.NotAvailable, LoginStorageAvailability.Locked),
            Row("keychainAuthFailedIsLocked", KeychainProbe.AuthFailed, LoginStorageAvailability.Locked),
            Row("keychainUnknownStatusIsUnsupported", KeychainProbe.Other, LoginStorageAvailability.Unsupported),
        )

        rows.forEach { row ->
            assertEquals(row.expected, decideKeychainAvailability(row.probe), row.name)
        }
    }
}
