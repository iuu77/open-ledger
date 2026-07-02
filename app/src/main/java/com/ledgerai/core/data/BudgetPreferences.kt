package com.ledgerai.core.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.ledgerai.core.model.Budget
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.YearMonth

private val Context.dataStore by preferencesDataStore(name = "ledger_settings")

class BudgetPreferences(private val context: Context) {
    private val monthlyBudgetKey = longPreferencesKey("monthly_budget_cents")
    private val demoSeedVersionKey = intPreferencesKey("demo_seed_version")
    private val secondaryPasswordKey = stringPreferencesKey("secondary_password")

    val monthlyBudget: Flow<Budget> = context.dataStore.data.map { prefs ->
        Budget(
            month = YearMonth.now(),
            amountCents = prefs[monthlyBudgetKey] ?: 500_000L,
            warningRatio = 0.8f,
        )
    }

    suspend fun setMonthlyBudget(cents: Long) {
        context.dataStore.edit { prefs ->
            prefs[monthlyBudgetKey] = cents.coerceAtLeast(0)
        }
    }

    val demoSeedVersion: Flow<Int> = context.dataStore.data.map { prefs ->
        prefs[demoSeedVersionKey] ?: 0
    }

    suspend fun setDemoSeedVersion(version: Int) {
        context.dataStore.edit { prefs ->
            prefs[demoSeedVersionKey] = version.coerceAtLeast(0)
        }
    }

    suspend fun demoSeedVersionOnce(): Int = demoSeedVersion.first()

    val secondaryPassword: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[secondaryPasswordKey] ?: DEFAULT_SECONDARY_PASSWORD
    }

    suspend fun secondaryPasswordOnce(): String = secondaryPassword.first()

    suspend fun setSecondaryPassword(password: String) {
        context.dataStore.edit { prefs ->
            prefs[secondaryPasswordKey] = password.ifBlank { DEFAULT_SECONDARY_PASSWORD }
        }
    }

    companion object {
        const val DEFAULT_SECONDARY_PASSWORD = "0000"
    }
}
