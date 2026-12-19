package io.github.cryptorodeo.bouncer.backup

import io.github.cryptorodeo.bouncer.otp.Account
import io.github.cryptorodeo.bouncer.otp.OtpType
import io.github.cryptorodeo.bouncer.otp.StoredAccount

/**
 * What a restore changes. [toSave] are accounts to write with their backup secret;
 * [counterRaises] maps a kept account's id to its new HOTP counter; [kept] counts accounts left as they are.
 */
data class RestorePlan(val toSave: List<Account>, val counterRaises: Map<Long, Long>, val kept: Int)

/**
 * A restore never replaces a secret the phone can still read: the account there may have been
 * re-enrolled since the backup. Only accounts that are new, or whose secret is unreadable
 * ([unreadableIds]), are saved. An HOTP counter never moves backwards.
 */
fun planRestore(existing: List<StoredAccount>, restored: List<Account>, unreadableIds: Set<Long>): RestorePlan {
    val toSave = mutableListOf<Account>()
    val counterRaises = mutableMapOf<Long, Long>()
    var kept = 0
    for (account in restored) {
        val match = existing.firstOrNull { it.matches(account) }
        when {
            match == null -> toSave += account
            match.id in unreadableIds -> toSave += account.withCounterAtLeast(match)
            else -> {
                kept++
                if (bothHotp(match, account) && account.counter > match.counter) counterRaises[match.id] = account.counter
            }
        }
    }
    return RestorePlan(toSave, counterRaises, kept)
}

private fun Account.withCounterAtLeast(match: StoredAccount) =
    if (bothHotp(match, this)) copy(counter = maxOf(counter, match.counter)) else this

private fun bothHotp(stored: StoredAccount, account: Account) =
    stored.type == OtpType.HOTP && account.type == OtpType.HOTP

private fun StoredAccount.matches(account: Account) =
    issuer.equals(account.issuer, ignoreCase = true) && label.equals(account.label, ignoreCase = true)
