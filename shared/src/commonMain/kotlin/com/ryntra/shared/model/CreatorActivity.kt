package com.ryntra.shared.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Something worth a notification that Modrinth itself never sends one for. */
enum class CreatorAlertKind {
    /** Revenue moved from pending to available to withdraw. */
    RevenueAvailable,

    /** A withdrawal reached the payout method. */
    WithdrawalCompleted,

    /** A withdrawal failed or was cancelled, so the money is back in the balance. */
    WithdrawalFailed,

    DownloadMilestone,
    FollowerMilestone,
}

/**
 * One alert. Flat rather than a sealed type so Swift can read it: the project fields are set
 * for milestones, [amount] for money. [id] is stable, so a re-run never posts it twice.
 */
data class CreatorAlert(
    val kind: CreatorAlertKind,
    val id: String,
    val projectId: String? = null,
    val projectTitle: String? = null,
    val milestone: Long? = null,
    val amount: Double? = null,
) {
    // For Swift, which cannot switch on a bridged Kotlin enum reliably.
    val isRevenueAvailable: Boolean get() = kind == CreatorAlertKind.RevenueAvailable
    val isWithdrawalCompleted: Boolean get() = kind == CreatorAlertKind.WithdrawalCompleted
    val isWithdrawalFailed: Boolean get() = kind == CreatorAlertKind.WithdrawalFailed
    val isDownloadMilestone: Boolean get() = kind == CreatorAlertKind.DownloadMilestone
    val isFollowerMilestone: Boolean get() = kind == CreatorAlertKind.FollowerMilestone
}

/** What the last background check saw, stored by each platform as an opaque string. */
@Serializable
data class CreatorActivitySnapshot(
    val downloads: Map<String, Long> = emptyMap(),
    val followers: Map<String, Long> = emptyMap(),
    val seenIncome: Set<String> = emptySet(),
    val withdrawalStatuses: Map<String, String> = emptyMap(),
    // Money is compared only once a check has read it; a token without payout access never does.
    val hasWallet: Boolean = false,
)

data class CreatorActivityResult(
    val alerts: List<CreatorAlert>,
    val snapshot: String,
)

/**
 * Compares a background check with the previous one. Modrinth sends notifications for
 * versions, invites and moderation, but nothing when money arrives or a project crosses a
 * round number; this fills that gap from data the app already reads.
 *
 * The first check only records: without a baseline every existing balance and download
 * count would read as news.
 */
object CreatorActivityTracker {
    val DOWNLOAD_MILESTONES: List<Long> = listOf(
        100, 500, 1_000, 5_000, 10_000, 25_000, 50_000, 100_000, 250_000, 500_000,
        1_000_000, 2_500_000, 5_000_000, 10_000_000, 25_000_000, 50_000_000, 100_000_000,
    )
    val FOLLOWER_MILESTONES: List<Long> = listOf(
        10, 50, 100, 250, 500, 1_000, 2_500, 5_000, 10_000, 25_000, 50_000, 100_000,
    )

    private val json = Json { ignoreUnknownKeys = true }

    /**
     * [transactions] is null when the wallet could not be read; the money part of the
     * previous snapshot is then kept as it was, so nothing is announced late or twice.
     */
    fun compare(
        previousSnapshot: String?,
        projects: List<Project>,
        transactions: List<WalletTransaction>?,
    ): CreatorActivityResult {
        val previous = previousSnapshot?.let { runCatching { json.decodeFromString<CreatorActivitySnapshot>(it) }.getOrNull() }
        val current = CreatorActivitySnapshot(
            downloads = projects.associate { it.id to it.downloads },
            followers = projects.associate { it.id to it.followers },
            seenIncome = transactions?.filter { it.isIncome }?.map(::incomeKey)?.toSet()
                ?: previous?.seenIncome.orEmpty(),
            withdrawalStatuses = transactions
                ?.filter { !it.isIncome && !it.id.isNullOrBlank() }
                ?.associate { it.id!! to (it.status ?: PayoutStatus.Unknown).apiValue }
                ?: previous?.withdrawalStatuses.orEmpty(),
            hasWallet = transactions != null || previous?.hasWallet == true,
        )
        val alerts = if (previous == null) {
            emptyList()
        } else {
            milestones(previous, projects) + money(previous, transactions)
        }
        return CreatorActivityResult(alerts, json.encodeToString(CreatorActivitySnapshot.serializer(), current))
    }

    private fun milestones(previous: CreatorActivitySnapshot, projects: List<Project>): List<CreatorAlert> =
        projects.flatMap { project ->
            listOfNotNull(
                crossed(previous.downloads[project.id], project.downloads, DOWNLOAD_MILESTONES)?.let {
                    CreatorAlert(CreatorAlertKind.DownloadMilestone, "downloads:${project.id}:$it", project.id, project.title, it)
                },
                crossed(previous.followers[project.id], project.followers, FOLLOWER_MILESTONES)?.let {
                    CreatorAlert(CreatorAlertKind.FollowerMilestone, "followers:${project.id}:$it", project.id, project.title, it)
                },
            )
        }

    /** The highest milestone passed since last time; a project seen for the first time passes none. */
    private fun crossed(before: Long?, now: Long, milestones: List<Long>): Long? {
        if (before == null || now <= before) return null
        return milestones.lastOrNull { it in (before + 1)..now }
    }

    private fun money(previous: CreatorActivitySnapshot, transactions: List<WalletTransaction>?): List<CreatorAlert> {
        if (transactions == null || !previous.hasWallet) return emptyList()
        val income = transactions
            .filter { it.isIncome && incomeKey(it) !in previous.seenIncome }
            .map { CreatorAlert(CreatorAlertKind.RevenueAvailable, "income:${incomeKey(it)}", amount = it.amount) }
        val withdrawals = transactions.mapNotNull { transaction ->
            val id = transaction.id?.takeIf { !transaction.isIncome && it.isNotBlank() } ?: return@mapNotNull null
            val before = previous.withdrawalStatuses[id] ?: return@mapNotNull null
            val now = transaction.status ?: return@mapNotNull null
            if (now.apiValue == before) return@mapNotNull null
            val kind = when (now) {
                PayoutStatus.Success -> CreatorAlertKind.WithdrawalCompleted
                PayoutStatus.Failed, PayoutStatus.Cancelled -> CreatorAlertKind.WithdrawalFailed
                else -> return@mapNotNull null
            }
            CreatorAlert(kind, "withdrawal:$id:${now.apiValue}", amount = transaction.amount)
        }
        return income + withdrawals
    }

    private fun incomeKey(transaction: WalletTransaction): String =
        "${transaction.created}|${transaction.amount}|${transaction.payoutSource.orEmpty()}"
}
