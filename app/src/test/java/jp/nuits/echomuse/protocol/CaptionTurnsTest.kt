package jp.nuits.echomuse.protocol

import jp.nuits.echomuse.service.CaptionTurns
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class CaptionTurnsTest {
    @Test
    fun turnsReplaceEachOtherAndFinalReplacesPartials() {
        val c = CaptionTurns()
        c.user("a", "今日の", final = false, replyPlaying = false)
        c.user("a", "てんき", final = false, replyPlaying = false)
        assertEquals("今日のてんき", c.userText)
        c.user("other-id", "今日の天気は？", final = true, replyPlaying = false)
        assertEquals("今日の天気は？", c.userText)
        c.reply("r1", "確認します。")
        c.reply("r2", "晴れ")
        c.reply("r2", "です。")
        assertEquals("確認します。\n晴れです。", c.museText)
        c.replyDone("r2", "晴れです。")
        assertEquals("確認します。\n晴れです。", c.museText)

        c.user("b", "ありがとう", final = true, replyPlaying = false)
        assertEquals("ありがとう", c.userText)
        assertEquals("", c.museText)
        c.replyDone("r3", "どういたしまして")
        assertEquals("どういたしまして", c.museText)
    }

    @Test
    fun lateWordsKeepTheReplyAlreadyPlaying() {
        val c = CaptionTurns()
        c.user("a", "一つ目", final = true, replyPlaying = false)
        c.reply("r1", "返事1")
        c.reply("r2", "返事2")
        c.user("b", "二つ目", final = true, replyPlaying = true)
        assertEquals("二つ目", c.userText)
        assertEquals("返事2", c.museText)
        c.reply("r2", "の続き")
        assertEquals("返事2の続き", c.museText)
    }

    @Test
    fun blankWordsAreIgnoredAndPausesAreJoined() {
        val c = CaptionTurns()
        c.user("a", "えっと", final = true, replyPlaying = false)
        c.user("b", "  ", final = true, replyPlaying = false)
        c.user("c", "明日の予定", final = true, replyPlaying = false)
        assertEquals("えっと 明日の予定", c.userText)
        assertEquals("", c.museText)
    }

    @Test
    fun userTranscriptEventsAreParsed() {
        val prefix = "conversation.item.input_audio_transcription."
        val delta = userTranscriptOf(JSONObject().put("type", prefix + "delta").put("item_id", "i").put("delta", "こん"))
        assertEquals(VoiceCallEvent.UserTranscript("i", "こん", final = false), delta)
        val done = userTranscriptOf(JSONObject().put("type", prefix + "completed").put("item_id", "i").put("transcript", "こんにちは"))
        assertEquals(VoiceCallEvent.UserTranscript("i", "こんにちは", final = true), done)
        assertNull(userTranscriptOf(JSONObject().put("type", prefix + "completed")))
        assertNull(userTranscriptOf(JSONObject().put("type", "response.output_audio_transcript.delta").put("delta", "x")))
    }
}
