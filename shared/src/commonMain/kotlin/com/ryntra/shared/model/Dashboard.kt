package com.ryntra.shared.model

import kotlinx.serialization.Serializable

@Serializable
data class Dashboard(
    val account: Account,
    val projects: List<Project>,
    val organizations: List<Organization>,
)
