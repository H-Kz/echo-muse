package jp.nuits.echomuse.service

/** Splits the running call transcript into the latest user utterance and Muse's reply to it. */
internal class CaptionTurns {
    private val heard = StringBuilder()
    private val partial = StringBuilder()
    private var partialItem: String? = null
    private val reply = StringBuilder()
    private var replyId: String? = null
    private var replyStart = 0

    @get:Synchronized
    val userText: String
        get() = listOf(heard.toString(), partial.toString()).filter { it.isNotBlank() }.joinToString(" ").takeLast(MAX_CHARS)

    @get:Synchronized
    val museText: String
        get() = reply.toString().trim().takeLast(MAX_CHARS)

    /**
     * The mic is gated while Muse speaks, so words arriving while [replyPlaying] belong to the
     * utterance being answered and must not clear that answer.
     */
    @Synchronized
    fun user(itemId: String?, text: String, final: Boolean, replyPlaying: Boolean) {
        if (text.isBlank() && partialItem == null) return
        if (partialItem == null) beginUtterance(replyPlaying)
        if (final) {
            // The final may carry another item id than its deltas, so it closes whichever is open.
            partial.setLength(0)
            partialItem = null
            if (text.isNotBlank()) {
                if (heard.isNotEmpty()) heard.append(' ')
                heard.append(text.trim())
            }
        } else {
            partialItem = itemId.orEmpty()
            partial.append(text)
        }
    }

    @Synchronized
    fun reply(responseId: String?, text: String) {
        if (responseId != replyId || reply.isEmpty()) {
            replyId = responseId
            if (reply.isNotEmpty()) reply.append("\n")
            replyStart = reply.length
        }
        reply.append(text)
    }

    /** Uses the full text only when no deltas were received for this turn. */
    @Synchronized
    fun replyDone(responseId: String?, text: String) {
        if (reply.isEmpty()) reply(responseId, text)
    }

    private fun beginUtterance(replyPlaying: Boolean) {
        if (reply.isEmpty()) return
        heard.setLength(0)
        if (replyPlaying) reply.delete(0, replyStart) else reply.setLength(0)
        replyStart = 0
    }

    private companion object {
        const val MAX_CHARS = 2400
    }
}
