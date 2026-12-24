package com.deff.browsera

/** HTTP response rules for normal file downloads. */
internal object TransferResponsePolicy {
    fun requiresRestart(offset: Long, responseCode: Int): Boolean =
        offset > 0L && responseCode != 206

    fun isFreshResponseValid(responseCode: Int): Boolean = responseCode == 200
}
