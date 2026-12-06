package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.gameDataStore: DataStore<Preferences> by preferencesDataStore(name = "bus_jam_prefs")

data class PlayerProgress(
  val currentLevel: Int = 1,
  val coins: Int = 160,
  val boardBoosters: Int = 0,
  val refreshBoosters: Int = 0,
  val vipBoosters: Int = 0,
  val soundEnabled: Boolean = true,
  val vibrationEnabled: Boolean = true,
  val cloudSaveEnabled: Boolean = true,
  val languageLabel: String = "English",
  val noAdsUnlocked: Boolean = false,
  val starterPackClaimed: Boolean = false,
  val passengerSizeScale: Float = 1.0f,
  val passengerHeadScale: Float = 1.0f,
  val passengerWidthScale: Float = 1.0f,
  val passengerHeightScale: Float = 1.0f,
  val freeRewardTopCooldownUntilMs: Long = 0L,
  val freeRewardAdsCollectedCount: Int = 0,
  val freeRewardAdsResetUntilMs: Long = 0L,
)

class GamePreferencesRepository(private val context: Context) {

  private object Keys {
    val CURRENT_LEVEL = intPreferencesKey("current_level")
    val COINS = intPreferencesKey("coins")
    val BOARD_BOOSTERS = intPreferencesKey("board_boosters")
    val REFRESH_BOOSTERS = intPreferencesKey("refresh_boosters")
    val VIP_BOOSTERS = intPreferencesKey("vip_boosters")
    val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
    val VIBRATION_ENABLED = booleanPreferencesKey("vibration_enabled")
    val CLOUD_SAVE_ENABLED = booleanPreferencesKey("cloud_save_enabled")
    val LANGUAGE_LABEL = stringPreferencesKey("language_label")
    val NO_ADS_UNLOCKED = booleanPreferencesKey("no_ads_unlocked")
    val STARTER_PACK_CLAIMED = booleanPreferencesKey("starter_pack_claimed")
    val PASSENGER_SIZE_SCALE = floatPreferencesKey("passenger_size_scale")
    val PASSENGER_HEAD_SCALE = floatPreferencesKey("passenger_head_scale")
    val PASSENGER_WIDTH_SCALE = floatPreferencesKey("passenger_width_scale")
    val PASSENGER_HEIGHT_SCALE = floatPreferencesKey("passenger_height_scale")
    val ACTIVE_LEVEL_SNAPSHOT = stringPreferencesKey("active_level_snapshot")
    val FREE_REWARD_TOP_COOLDOWN_UNTIL_MS = longPreferencesKey("free_reward_top_cooldown_until_ms")
    val FREE_REWARD_ADS_COLLECTED_COUNT = intPreferencesKey("free_reward_ads_collected_count")
    val FREE_REWARD_ADS_RESET_UNTIL_MS = longPreferencesKey("free_reward_ads_reset_until_ms")
  }

  val progressFlow: Flow<PlayerProgress> =
    context.gameDataStore.data.map { prefs ->
      val rawAdsCount = (prefs[Keys.FREE_REWARD_ADS_COLLECTED_COUNT] ?: 0).coerceIn(0, 4)
      val rawAdsResetUntil = (prefs[Keys.FREE_REWARD_ADS_RESET_UNTIL_MS] ?: 0L).coerceAtLeast(0L)
      val isAdsCycleExpired = rawAdsResetUntil > 0L && System.currentTimeMillis() >= rawAdsResetUntil
      PlayerProgress(
        currentLevel = (prefs[Keys.CURRENT_LEVEL] ?: 1).coerceAtLeast(1),
        coins = (prefs[Keys.COINS] ?: 160).coerceAtLeast(0),
        boardBoosters = (prefs[Keys.BOARD_BOOSTERS] ?: 0).coerceAtLeast(0),
        refreshBoosters = (prefs[Keys.REFRESH_BOOSTERS] ?: 0).coerceAtLeast(0),
        vipBoosters = (prefs[Keys.VIP_BOOSTERS] ?: 0).coerceAtLeast(0),
        soundEnabled = prefs[Keys.SOUND_ENABLED] ?: true,
        vibrationEnabled = prefs[Keys.VIBRATION_ENABLED] ?: true,
        cloudSaveEnabled = prefs[Keys.CLOUD_SAVE_ENABLED] ?: true,
        languageLabel = prefs[Keys.LANGUAGE_LABEL] ?: "English",
        noAdsUnlocked = prefs[Keys.NO_ADS_UNLOCKED] ?: false,
        starterPackClaimed = prefs[Keys.STARTER_PACK_CLAIMED] ?: false,
        passengerSizeScale = (prefs[Keys.PASSENGER_SIZE_SCALE] ?: 1.0f).coerceIn(0.65f, 1.50f),
        passengerHeadScale = (prefs[Keys.PASSENGER_HEAD_SCALE] ?: 1.0f).coerceIn(0.65f, 1.65f),
        passengerWidthScale = (prefs[Keys.PASSENGER_WIDTH_SCALE] ?: 1.0f).coerceIn(0.65f, 1.65f),
        passengerHeightScale = (prefs[Keys.PASSENGER_HEIGHT_SCALE] ?: 1.0f).coerceIn(0.65f, 1.65f),
        freeRewardTopCooldownUntilMs = (prefs[Keys.FREE_REWARD_TOP_COOLDOWN_UNTIL_MS] ?: 0L).coerceAtLeast(0L),
        freeRewardAdsCollectedCount = if (isAdsCycleExpired) 0 else rawAdsCount,
        freeRewardAdsResetUntilMs = if (isAdsCycleExpired) 0L else rawAdsResetUntil,
      )
    }

  suspend fun saveCurrentLevel(level: Int) {
    val normalized = level.coerceAtLeast(1)
    context.gameDataStore.edit { prefs ->
      if (prefs[Keys.CURRENT_LEVEL] != normalized) {
        prefs.remove(Keys.ACTIVE_LEVEL_SNAPSHOT)
      }
      prefs[Keys.CURRENT_LEVEL] = normalized
    }
  }

  suspend fun saveCurrentLevelAndSnapshot(level: Int, snapshotJson: String?) {
    val normalized = level.coerceAtLeast(1)
    context.gameDataStore.edit { prefs ->
      prefs[Keys.CURRENT_LEVEL] = normalized
      if (snapshotJson != null) {
        prefs[Keys.ACTIVE_LEVEL_SNAPSHOT] = snapshotJson
      } else {
        prefs.remove(Keys.ACTIVE_LEVEL_SNAPSHOT)
      }
    }
  }

  suspend fun readActiveLevelSnapshot(): String? {
    return context.gameDataStore.data.first()[Keys.ACTIVE_LEVEL_SNAPSHOT]
  }

  suspend fun saveActiveLevelSnapshot(snapshotJson: String) {
    context.gameDataStore.edit { it[Keys.ACTIVE_LEVEL_SNAPSHOT] = snapshotJson }
  }

  suspend fun clearActiveLevelSnapshot() {
    context.gameDataStore.edit { it.remove(Keys.ACTIVE_LEVEL_SNAPSHOT) }
  }

  suspend fun setCoins(coins: Int) {
    context.gameDataStore.edit { it[Keys.COINS] = coins.coerceAtLeast(0) }
  }

  suspend fun adjustCoins(delta: Int) {
    context.gameDataStore.edit { prefs ->
      val current = prefs[Keys.COINS] ?: 160
      prefs[Keys.COINS] = (current + delta).coerceAtLeast(0)
    }
  }

  suspend fun setBoosterCount(board: Int? = null, refresh: Int? = null, vip: Int? = null) {
    context.gameDataStore.edit { prefs ->
      board?.let { prefs[Keys.BOARD_BOOSTERS] = it.coerceAtLeast(0) }
      refresh?.let { prefs[Keys.REFRESH_BOOSTERS] = it.coerceAtLeast(0) }
      vip?.let { prefs[Keys.VIP_BOOSTERS] = it.coerceAtLeast(0) }
    }
  }

  suspend fun setSoundEnabled(enabled: Boolean) {
    context.gameDataStore.edit { it[Keys.SOUND_ENABLED] = enabled }
  }

  suspend fun setVibrationEnabled(enabled: Boolean) {
    context.gameDataStore.edit { it[Keys.VIBRATION_ENABLED] = enabled }
  }

  suspend fun setCloudSaveEnabled(enabled: Boolean) {
    context.gameDataStore.edit { it[Keys.CLOUD_SAVE_ENABLED] = enabled }
  }

  suspend fun setLanguageLabel(label: String) {
    context.gameDataStore.edit { it[Keys.LANGUAGE_LABEL] = label }
  }

  suspend fun setPassengerSizeScale(scale: Float) {
    context.gameDataStore.edit { it[Keys.PASSENGER_SIZE_SCALE] = scale.coerceIn(0.65f, 1.50f) }
  }

  suspend fun setPassengerHeadScale(scale: Float) {
    context.gameDataStore.edit { it[Keys.PASSENGER_HEAD_SCALE] = scale.coerceIn(0.65f, 1.65f) }
  }

  suspend fun setPassengerWidthScale(scale: Float) {
    context.gameDataStore.edit { it[Keys.PASSENGER_WIDTH_SCALE] = scale.coerceIn(0.65f, 1.65f) }
  }

  suspend fun setPassengerHeightScale(scale: Float) {
    context.gameDataStore.edit { it[Keys.PASSENGER_HEIGHT_SCALE] = scale.coerceIn(0.65f, 1.65f) }
  }

  suspend fun resetPassengerTuning() {
    context.gameDataStore.edit {
      it[Keys.PASSENGER_SIZE_SCALE] = 1.0f
      it[Keys.PASSENGER_HEAD_SCALE] = 1.0f
      it[Keys.PASSENGER_WIDTH_SCALE] = 1.0f
      it[Keys.PASSENGER_HEIGHT_SCALE] = 1.0f
    }
  }

  suspend fun claimStarterPack() {
    context.gameDataStore.edit { prefs ->
      if (prefs[Keys.STARTER_PACK_CLAIMED] != true) {
        prefs[Keys.STARTER_PACK_CLAIMED] = true
        val coins = prefs[Keys.COINS] ?: 160
        prefs[Keys.COINS] = coins + 1000
        prefs[Keys.BOARD_BOOSTERS] = (prefs[Keys.BOARD_BOOSTERS] ?: 0) + 2
        prefs[Keys.REFRESH_BOOSTERS] = (prefs[Keys.REFRESH_BOOSTERS] ?: 0) + 2
        prefs[Keys.VIP_BOOSTERS] = (prefs[Keys.VIP_BOOSTERS] ?: 0) + 2
      }
    }
  }

  suspend fun unlockNoAds() {
    context.gameDataStore.edit { it[Keys.NO_ADS_UNLOCKED] = true }
  }

  suspend fun claimNoAdsPack() {
    context.gameDataStore.edit { prefs ->
      if (prefs[Keys.NO_ADS_UNLOCKED] != true) {
        prefs[Keys.NO_ADS_UNLOCKED] = true
        val coins = prefs[Keys.COINS] ?: 160
        prefs[Keys.COINS] = coins + 1000
        prefs[Keys.BOARD_BOOSTERS] = (prefs[Keys.BOARD_BOOSTERS] ?: 0) + 1
        prefs[Keys.REFRESH_BOOSTERS] = (prefs[Keys.REFRESH_BOOSTERS] ?: 0) + 1
        prefs[Keys.VIP_BOOSTERS] = (prefs[Keys.VIP_BOOSTERS] ?: 0) + 1
      }
    }
  }

  suspend fun claimSmallPack() {
    context.gameDataStore.edit { prefs ->
      val coins = prefs[Keys.COINS] ?: 160
      prefs[Keys.COINS] = coins + 5000
      prefs[Keys.BOARD_BOOSTERS] = (prefs[Keys.BOARD_BOOSTERS] ?: 0) + 1
      prefs[Keys.REFRESH_BOOSTERS] = (prefs[Keys.REFRESH_BOOSTERS] ?: 0) + 1
      prefs[Keys.VIP_BOOSTERS] = (prefs[Keys.VIP_BOOSTERS] ?: 0) + 1
    }
  }

  suspend fun claimFreeRewardTopBonus(
    amount: Int = 100,
    cooldownMs: Long = 3_600_000L,
  ): Boolean {
    var claimed = false
    val nowMs = System.currentTimeMillis()
    context.gameDataStore.edit { prefs ->
      val currentCooldownUntil = prefs[Keys.FREE_REWARD_TOP_COOLDOWN_UNTIL_MS] ?: 0L
      if (nowMs >= currentCooldownUntil) {
        val coins = prefs[Keys.COINS] ?: 160
        prefs[Keys.COINS] = (coins + amount).coerceAtLeast(0)
        prefs[Keys.FREE_REWARD_TOP_COOLDOWN_UNTIL_MS] = nowMs + cooldownMs
        claimed = true
      }
    }
    return claimed
  }

  suspend fun claimFreeRewardAdSlot(
    slotIndex: Int,
    amount: Int,
    resetDurationMs: Long = 12L * 60L * 60L * 1000L,
  ): Boolean {
    if (slotIndex !in 0..3) return false
    var claimed = false
    val nowMs = System.currentTimeMillis()
    context.gameDataStore.edit { prefs ->
      var currentCount = (prefs[Keys.FREE_REWARD_ADS_COLLECTED_COUNT] ?: 0).coerceIn(0, 4)
      var currentResetUntil = (prefs[Keys.FREE_REWARD_ADS_RESET_UNTIL_MS] ?: 0L).coerceAtLeast(0L)
      if (currentResetUntil > 0L && nowMs >= currentResetUntil) {
        currentCount = 0
        currentResetUntil = 0L
        prefs[Keys.FREE_REWARD_ADS_COLLECTED_COUNT] = 0
        prefs[Keys.FREE_REWARD_ADS_RESET_UNTIL_MS] = 0L
      }
      if (slotIndex == currentCount && currentCount in 0..3) {
        val coins = prefs[Keys.COINS] ?: 160
        prefs[Keys.COINS] = (coins + amount).coerceAtLeast(0)
        prefs[Keys.FREE_REWARD_ADS_COLLECTED_COUNT] = currentCount + 1
        if (currentResetUntil <= nowMs) {
          prefs[Keys.FREE_REWARD_ADS_RESET_UNTIL_MS] = nowMs + resetDurationMs
        }
        claimed = true
      }
    }
    return claimed
  }

  suspend fun resetFreeRewardAdsIfExpired() {
    val nowMs = System.currentTimeMillis()
    context.gameDataStore.edit { prefs ->
      val currentResetUntil = (prefs[Keys.FREE_REWARD_ADS_RESET_UNTIL_MS] ?: 0L).coerceAtLeast(0L)
      val currentCount = (prefs[Keys.FREE_REWARD_ADS_COLLECTED_COUNT] ?: 0).coerceIn(0, 4)
      if ((currentResetUntil > 0L && nowMs >= currentResetUntil) || (currentResetUntil == 0L && currentCount != 0)) {
        prefs[Keys.FREE_REWARD_ADS_COLLECTED_COUNT] = 0
        prefs[Keys.FREE_REWARD_ADS_RESET_UNTIL_MS] = 0L
      }
    }
  }
}
