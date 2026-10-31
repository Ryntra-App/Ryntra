package com.ryntra.shared.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CreatorActivityTrackerTest {
    private fun project(downloads: Long, followers: Long = 0) =
        Project(id = "p1", title = "Sodium Plus", downloads = downloads, followers = followers)

    private val income = WalletTransaction(WalletTransactionKind.Income, "2026-10-01T00:00:00Z", 12.5)

    @Test
    fun firstCheckOnlyRecords() {
        val result = CreatorActivityTracker.compare(null, listOf(project(9_999_999)), listOf(income))
        assertTrue(result.alerts.isEmpty())
    }

    @Test
    fun crossingSeveralMilestonesAnnouncesTheHighest() {
        val baseline = CreatorActivityTracker.compare(null, listOf(project(900)), emptyList()).snapshot
        val alerts = CreatorActivityTracker.compare(baseline, listOf(project(12_000)), emptyList()).alerts
        assertEquals(listOf(10_000L), alerts.map { it.milestone })
        assertEquals(CreatorAlertKind.DownloadMilestone, alerts.single().kind)
    }

    @Test
    fun newIncomeAndFinishedWithdrawalAreAnnouncedOnce() {
        val withdrawal = WalletTransaction(
            WalletTransactionKind.Withdrawal, "2026-10-02T00:00:00Z", 40.0, id = "w1", status = PayoutStatus.InTransit,
        )
        val baseline = CreatorActivityTracker.compare(null, emptyList(), listOf(withdrawal)).snapshot
        val next = CreatorActivityTracker.compare(
            baseline,
            emptyList(),
            listOf(withdrawal.copy(status = PayoutStatus.Success), income),
        )
        assertEquals(
            setOf(CreatorAlertKind.RevenueAvailable, CreatorAlertKind.WithdrawalCompleted),
            next.alerts.map { it.kind }.toSet(),
        )
        val again = CreatorActivityTracker.compare(
            next.snapshot,
            emptyList(),
            listOf(withdrawal.copy(status = PayoutStatus.Success), income),
        )
        assertTrue(again.alerts.isEmpty())
    }

    @Test
    fun unreadableWalletKeepsTheMoneyBaseline() {
        val baseline = CreatorActivityTracker.compare(null, emptyList(), emptyList()).snapshot
        val blind = CreatorActivityTracker.compare(baseline, emptyList(), null)
        val back = CreatorActivityTracker.compare(blind.snapshot, emptyList(), listOf(income))
        assertEquals(listOf(CreatorAlertKind.RevenueAvailable), back.alerts.map { it.kind })
    }
}
