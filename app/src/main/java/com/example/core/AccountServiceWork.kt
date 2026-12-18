package com.example.core

import kotlinx.coroutines.Job
import kotlinx.coroutines.joinAll
import java.util.concurrent.ConcurrentHashMap

/** Retain cancelled service jobs until their writers actually finish, even after onDestroy. */
object AccountServiceWork {
    private val jobs = ConcurrentHashMap.newKeySet<Job>()

    fun register(job: Job) {
        jobs.add(job)
        job.invokeOnCompletion { jobs.remove(job) }
    }

    suspend fun cancelAndJoin() {
        while (true) {
            val running = jobs.toList()
            if (running.isEmpty()) return
            running.forEach { it.cancel() }
            running.joinAll()
        }
    }
}
