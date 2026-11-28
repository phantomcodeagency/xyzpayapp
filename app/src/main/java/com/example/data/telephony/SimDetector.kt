package com.example.data.telephony

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.telephony.SubscriptionInfo
import android.telephony.SubscriptionManager
import androidx.core.content.ContextCompat
import com.example.domain.DetectedSimInfo

object SimDetector {

    @SuppressLint("MissingPermission")
    fun detectActiveSims(context: Context): List<DetectedSimInfo> {
        val hasPhoneState = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_PHONE_STATE,
        ) == PackageManager.PERMISSION_GRANTED

        val hasPhoneNumbers = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_PHONE_NUMBERS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            hasPhoneState
        }

        if (!hasPhoneState && !hasPhoneNumbers) return emptyList()

        return try {
            val manager = context.getSystemService(SubscriptionManager::class.java) ?: return emptyList()
            val list: List<SubscriptionInfo> = manager.activeSubscriptionInfoList.orEmpty()
            list.map { info ->
                val number = readPhoneNumberCompat(manager, info, hasPhoneNumbers)
                DetectedSimInfo(
                    subscriptionId = info.subscriptionId,
                    slotIndex = info.simSlotIndex,
                    carrierName = info.carrierName?.toString().orEmpty(),
                    phoneNumber = number,
                )
            }.sortedBy { it.slotIndex }
        } catch (_: SecurityException) {
            emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun resolveSlotIndex(context: Context, subscriptionId: Int): Int {
        if (subscriptionId < 0) return -1
        return detectActiveSims(context)
            .firstOrNull { it.subscriptionId == subscriptionId }
            ?.slotIndex
            ?: -1
    }

    @Suppress("DEPRECATION")
    private fun readPhoneNumberCompat(
        manager: SubscriptionManager,
        info: SubscriptionInfo,
        hasPhoneNumbers: Boolean,
    ): String {
        if (!hasPhoneNumbers) return ""
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                manager.getPhoneNumber(info.subscriptionId).orEmpty()
            } else {
                info.number.orEmpty()
            }
        } catch (_: SecurityException) {
            ""
        } catch (_: Exception) {
            ""
        }
    }
}
