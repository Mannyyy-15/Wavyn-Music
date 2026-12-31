package iad1tya.echo.music.lyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricsParsersTest {

    // --- Search normalization ---

    @Test
    fun forLyricsSearch_stripsOfficialVideoAudioAndLyricsNoise() {
        assertEquals("Midnight City", "Midnight City (Official Video)".forLyricsSearch())
        assertEquals("Midnight City", "Midnight City [Official Music Video]".forLyricsSearch())
        assertEquals("Midnight City", "Midnight City (Official Audio)".forLyricsSearch())
        assertEquals("Midnight City", "Midnight City (Lyric Video)".forLyricsSearch())
        assertEquals("Midnight City", "Midnight City [Lyrics]".forLyricsSearch())
        assertEquals("Midnight City", "Midnight City (Visualizer) (4K) (HD)".forLyricsSearch())
        assertEquals("Midnight City", "Midnight City [Visualiser] (M/V)".forLyricsSearch())
        assertEquals("Midnight City", "Midnight City (HQ) (Full Song) (Official)".forLyricsSearch())
    }

    @Test
    fun forLyricsSearch_stripsFeaturingCreditsAndTrailingPunctuation() {
        assertEquals("Starboy", "Starboy (feat. Daft Punk) [Official Video]".forLyricsSearch())
        assertEquals("Starboy", "Starboy [ft. Daft Punk]".forLyricsSearch())
        assertEquals("Starboy", "Starboy (with Daft Punk)".forLyricsSearch())
        assertEquals("Starboy", "Starboy feat. Daft Punk".forLyricsSearch())
        assertEquals("Starboy", "Starboy ft Someone".forLyricsSearch())
        assertEquals("Starboy", "Starboy - (Official Audio)".forLyricsSearch())
        assertEquals("Starboy", "Starboy — [Lyrics]".forLyricsSearch())
        assertEquals("Starboy", "Starboy,   (Official)".forLyricsSearch())
    }

    @Test
    fun forLyricsSearch_preservesRecordingVersionTags() {
        assertEquals("Levitating (Remix)", "Levitating (Remix) (Official Video)".forLyricsSearch())
        assertEquals("Creep (Live)", "Creep (Live) [Official Audio]".forLyricsSearch())
        assertEquals("Everlong (Acoustic)", "Everlong (Acoustic) (Lyrics)".forLyricsSearch())
        assertEquals("Nightcall (Sped Up)", "Nightcall (Sped Up) [Visualizer]".forLyricsSearch())
        assertEquals("Resonance (Slowed)", "Resonance (Slowed) (HQ)".forLyricsSearch())
        assertEquals("Hallelujah (Cover)", "Hallelujah (Cover) (feat. Choir)".forLyricsSearch())
    }

    @Test
    fun forLyricsSearch_returnsTrimmedInputWhenStrippingWouldBlankIt() {
        assertEquals("(Official Video)", "  (Official Video)  ".forLyricsSearch())
    }

    @Test
    fun artistForLyricsSearch_trimsTopicSuffixAndWhitespace() {
        assertEquals("Daft Punk", "Daft Punk - Topic".artistForLyricsSearch())
        assertEquals("Daft Punk", "  Daft Punk - Topic".artistForLyricsSearch())
        assertEquals("Daft Punk", "  Daft Punk  ".artistForLyricsSearch())
        assertEquals("- Topic", " - Topic".artistForLyricsSearch())
    }

    // --- Offset math ---

    @Test
    fun clampLyricsOffsetMs_clampsToSupportedRange() {
        assertEquals(0, clampLyricsOffsetMs(0))
        assertEquals(1250, clampLyricsOffsetMs(1250))
        assertEquals(-1250, clampLyricsOffsetMs(-1250))
        assertEquals(MAX_LYRICS_OFFSET_MS, clampLyricsOffsetMs(MAX_LYRICS_OFFSET_MS))
        assertEquals(MIN_LYRICS_OFFSET_MS, clampLyricsOffsetMs(MIN_LYRICS_OFFSET_MS))
        assertEquals(MAX_LYRICS_OFFSET_MS, clampLyricsOffsetMs(9_999))
        assertEquals(MIN_LYRICS_OFFSET_MS, clampLyricsOffsetMs(-9_999))
        assertEquals(MAX_LYRICS_OFFSET_MS, clampLyricsOffsetMs(Int.MAX_VALUE))
        assertEquals(MIN_LYRICS_OFFSET_MS, clampLyricsOffsetMs(Int.MIN_VALUE))
    }

    @Test
    fun adjustedLyricsPosition_shiftsAndFloorsAtZero() {
        assertEquals(4_000L, adjustedLyricsPosition(5_000L, 1_000))
        assertEquals(6_000L, adjustedLyricsPosition(5_000L, -1_000))
        assertEquals(0L, adjustedLyricsPosition(500L, 1_000))
        assertEquals(0L, adjustedLyricsPosition(0L, 5_000))
        assertEquals(500L, adjustedLyricsPosition(0L, -500))
    }

    @Test
    fun adjustedLyricsSeekTarget_shiftsFloorsAndInvertsPosition() {
        assertEquals(5_000L, adjustedLyricsSeekTarget(4_000L, 1_000))
        assertEquals(5_000L, adjustedLyricsSeekTarget(6_000L, -1_000))
        assertEquals(0L, adjustedLyricsSeekTarget(500L, -1_000))
        assertEquals(0L, adjustedLyricsSeekTarget(0L, 0))
        assertEquals(8_500L, adjustedLyricsSeekTarget(adjustedLyricsPosition(8_500L, 1_200), 1_200))
        assertEquals(8_500L, adjustedLyricsSeekTarget(adjustedLyricsPosition(8_500L, -1_200), -1_200))
    }

    // --- Track offset persistence ---

    @Test
    fun decodeTrackOffsets_parsesValidNumericAndStringValuesWithClamping() {
        val json = """{"trackA":250,"trackB":-500,"trackC":0,"trackD":"300","high":9000,"low":-9000}"""

        assertEquals(
            mapOf(
                "trackA" to 250,
                "trackB" to -500,
                "trackC" to 0,
                "trackD" to 300,
                "high" to MAX_LYRICS_OFFSET_MS,
                "low" to MIN_LYRICS_OFFSET_MS,
            ),
            decodeTrackOffsets(json),
        )
    }

    @Test
    fun decodeTrackOffsets_skipsInvalidEntriesAndHandlesMalformedJsonSafely() {
        assertEquals(emptyMap<String, Int>(), decodeTrackOffsets(""))
        assertEquals(emptyMap<String, Int>(), decodeTrackOffsets("   "))
        assertEquals(emptyMap<String, Int>(), decodeTrackOffsets("{}"))
        assertEquals(emptyMap<String, Int>(), decodeTrackOffsets("{not valid json"))
        assertEquals(emptyMap<String, Int>(), decodeTrackOffsets("[1,2,3]"))
        assertEquals(emptyMap<String, Int>(), decodeTrackOffsets("null"))

        val mixed = """{"":100," ":200,"bad":"abc","obj":{},"arr":[],"nil":null,"good":-150}"""
        assertEquals(mapOf("good" to -150), decodeTrackOffsets(mixed))
    }

    @Test
    fun encodeTrackOffsets_sortsKeysFiltersBlanksAndClamps() {
        assertEquals("{}", encodeTrackOffsets(emptyMap()))
        val encoded = encodeTrackOffsets(
            mapOf(
                "b" to 9_000,
                " " to 100,
                "a" to -9_000,
                "c" to 0,
            ),
        )
        assertEquals("""{"a":-5000,"b":5000,"c":0}""", encoded)
    }

    @Test
    fun updateTrackOffset_addsUpdatesKeepsZeroAndRemovesOnNull() {
        var json = updateTrackOffset("", "id1", 400)
        assertEquals("""{"id1":400}""", json)

        json = updateTrackOffset(json, "id2", 8_000)
        assertEquals("""{"id1":400,"id2":5000}""", json)

        json = updateTrackOffset(json, "id1", 0)
        assertEquals("""{"id1":0,"id2":5000}""", json)
        assertEquals(0, decodeTrackOffsets(json)["id1"])

        json = updateTrackOffset(json, "id2", null)
        assertEquals("""{"id1":0}""", json)
    }

    @Test
    fun updateTrackOffset_ignoresBlankMediaIdAndRecoversFromMalformedJson() {
        assertEquals("""{"id1":100}""", updateTrackOffset("""{"id1":100}""", "  ", 500))
        assertEquals("""{"id1":-250}""", updateTrackOffset("{broken", "id1", -250))
        assertEquals("{}", updateTrackOffset("{broken", "id1", null))
    }

    // --- HTML entity decoding ---

    @Test
    fun decodeHtmlEntities_decodesNamedEntities() {
        assertEquals(
            "Rock & Roll <\"loud\"> 'live' now",
            decodeHtmlEntities("Rock &amp; Roll &lt;&quot;loud&quot;&gt; &apos;live&apos;&nbsp;now"),
        )
    }

    @Test
    fun decodeHtmlEntities_decodesDecimalAndHexCodePointsIncludingEmoji() {
        assertEquals("'A'\uD83D\uDE00", decodeHtmlEntities("&#39;&#65;&#x27;&#128512;"))
        assertEquals("\uD83D\uDE00\uD83C\uDFB5", decodeHtmlEntities("&#x1F600;&#x1f3b5;"))
    }

    @Test
    fun decodeHtmlEntities_doesNotDoubleDecodeAmpersandEntities() {
        assertEquals("&#39;", decodeHtmlEntities("&amp;#39;"))
        assertEquals("&#x27;", decodeHtmlEntities("&amp;#x27;"))
        assertEquals("&lt;", decodeHtmlEntities("&amp;lt;"))
        assertEquals("&amp;", decodeHtmlEntities("&amp;amp;"))
    }

    @Test
    fun decodeHtmlEntities_preservesTextWithoutAmpersandAndInvalidCodePoints() {
        val plain = "Plain lyric line"
        assertEquals(plain, decodeHtmlEntities(plain))
        assertEquals("&#x110000; &#99999999;", decodeHtmlEntities("&#x110000; &#99999999;"))
    }

    // --- TTML parsing & timestamps ---

    @Test
    fun parseTtmlTime_supportsSecondsMillisecondsMinutesAndHours() {
        assertEquals(12_500L, parseTtmlTime("12.5s"))
        assertEquals(500L, parseTtmlTime("500ms"))
        assertEquals(62_500L, parseTtmlTime("1:02.50"))
        assertEquals(3_723_250L, parseTtmlTime("01:02:03.25"))
        assertEquals(2_000L, parseTtmlTime("  2s  "))
        assertNull(parseTtmlTime(null))
        assertNull(parseTtmlTime(""))
        assertNull(parseTtmlTime("invalid"))
        assertNull(parseTtmlTime("1:2:3:4"))
    }

    @Test
    fun parseTtmlLyrics_parsesPrefixedTtmlWithNestedSyllablesBackgroundAndSkippedRoles() {
        val xml = """
            <tt xmlns="http://www.w3.org/ns/ttml" xmlns:ttm="http://www.w3.org/ns/ttml#metadata">
              <body>
                <div>
                  <p begin="0.0s" end="3.0s">
                    <span begin="0.0s" end="1.0s"><span begin="0.0s" end="0.4s">Hel</span><span begin="0.4s" end="1.0s">lo</span></span>
                    <span begin="1.0s" end="1.8s">world</span>
                    <span ttm:role="x-bg"><span begin="1.8s" end="2.2s">oh</span> <span begin="2.2s" end="2.6s">yeah</span></span>
                    <span ttm:role="x-translation">translated line</span>
                    <span ttm:role="x-roman">romanized line</span>
                  </p>
                </div>
              </body>
            </tt>
        """.trimIndent()

        val entries = parseTtmlLyrics(xml)
        assertEquals(1, entries.size)
        val line = entries.single()
        assertEquals(0L, line.time)
        assertEquals("Hello world", line.text)
        assertEquals(2, line.words.size)

        val hello = line.words[0]
        assertEquals("Hello", hello.text)
        assertEquals(0L, hello.startMs)
        assertEquals(1_000L, hello.endMs)
        assertEquals(
            listOf(
                LyricSyllable(0L, 400L, 0, 3),
                LyricSyllable(400L, 1_000L, 3, 5),
            ),
            hello.syllables,
        )

        val world = line.words[1]
        assertEquals("world", world.text)
        assertEquals(1_000L, world.startMs)
        assertEquals(1_800L, world.endMs)
        assertTrue(world.syllables.isEmpty())

        val bg = line.background!!
        assertEquals(1_800L, bg.time)
        assertEquals("oh yeah", bg.text)
        assertEquals(listOf("oh", "yeah"), bg.words.map { it.text })
    }

    @Test
    fun parseTtmlLyrics_parsesExpatStyleStrippedNamespacePrefixes() {
        val xml = """
            <tt>
              <head>
                <metadata>
                  <agent id="v1" type="person"/>
                  <agent id="v2" type="other"/>
                </metadata>
              </head>
              <body>
                <div>
                  <p begin="1s" end="3s" agent="v1">
                    <span begin="1s" end="2s">Stay</span>
                    <span role="x-bg" begin="2s" end="3s">here</span>
                    <span role="x-translation">skip translation</span>
                    <span role="x-roman">skip roman</span>
                  </p>
                  <p begin="3s" end="4s" agent="v2">
                    <span begin="3s" end="4s">Now</span>
                  </p>
                </div>
              </body>
            </tt>
        """.trimIndent()

        val entries = parseTtmlLyrics(xml)
        assertEquals(2, entries.size)
        assertEquals("Stay", entries[0].text)
        assertEquals("here", entries[0].background?.text)
        assertEquals(LyricAlignment.Start, entries[0].alignment)
        assertEquals("Now", entries[1].text)
        assertEquals(LyricAlignment.End, entries[1].alignment)
    }

    @Test
    fun parseTtmlLyrics_parsesLineOnlyAndMixedTimestampUnits() {
        val xml = """
            <tt>
              <body>
                <div>
                  <p begin="500ms" end="1.5s">Intro</p>
                  <p begin="01:02.50" end="01:05.00">Minute line</p>
                  <p begin="01:02:03.25" end="01:02:06.00">Hour line</p>
                </div>
              </body>
            </tt>
        """.trimIndent()

        val entries = parseTtmlLyrics(xml)
        assertEquals(listOf(500L, 62_500L, 3_723_250L), entries.map { it.time })
        assertEquals(listOf(1_500L, 65_000L, 3_726_000L), entries.map { it.sungUntilMs })
        assertTrue(entries.all { it.words.isEmpty() })
    }

    @Test
    fun parseTtmlLyrics_assignsDuetAlignmentsAndSortsByTime() {
        val xml = """
            <tt xmlns:ttm="http://www.w3.org/ns/ttml#metadata">
              <head>
                <metadata>
                  <ttm:agent xml:id="v1" type="person"/>
                  <ttm:agent xml:id="v2" type="other"/>
                  <ttm:agent xml:id="v1000" type="group"/>
                </metadata>
              </head>
              <body>
                <div>
                  <p begin="3s" end="4s" ttm:agent="v1000">Together</p>
                  <p begin="2s" end="3s" ttm:agent="v2">Second</p>
                  <p begin="1s" end="2s" ttm:agent="v1">First</p>
                </div>
              </body>
            </tt>
        """.trimIndent()

        val entries = parseTtmlLyrics(xml)
        assertEquals(listOf("First", "Second", "Together"), entries.map { it.text })
        assertEquals(
            listOf(LyricAlignment.Start, LyricAlignment.End, LyricAlignment.Start),
            entries.map { it.alignment },
        )
    }

    @Test
    fun parseTtmlLyrics_handlesMalformedXmlAndDoctypeSafely() {
        assertTrue(parseTtmlLyrics("<tt><broken").isEmpty())
        assertTrue(
            parseTtmlLyrics("""<!DOCTYPE tt [<!ENTITY xxe "bad">]><tt><p begin="0s" end="1s">&xxe;</p></tt>""")
                .isEmpty(),
        )
    }

    // --- Enhanced LRC parsing ---

    @Test
    fun parseEnhancedLrc_parsesWordStampsAndUsesNextLineAsEnd() {
        val raw = """
            [00:01.00]<00:01.00>Hello <00:01.50>world
            [00:03.00]<00:03.00>Next <00:03.40>line
        """.trimIndent()

        val entries = parseEnhancedLrc(raw)
        assertEquals(2, entries.size)
        assertEquals("Hello world", entries[0].text)
        assertEquals(1_000L, entries[0].words[0].startMs)
        assertEquals(1_500L, entries[0].words[0].endMs)
        assertEquals(1_500L, entries[0].words[1].startMs)
        assertEquals(3_000L, entries[0].words[1].endMs)
        assertEquals(3_400L, entries[1].words[1].startMs)
        assertEquals(4_200L, entries[1].words[1].endMs)
    }

    @Test
    fun parseEnhancedLrc_dropsDoubleClosingStamps() {
        val raw = "[00:01.00]<00:01.00>Hello <00:01.50>world<00:02.10><00:02.50>"

        val entries = parseEnhancedLrc(raw)
        assertEquals(1, entries.size)
        val line = entries.single()
        assertEquals("Hello world", line.text)
        assertEquals(listOf("Hello", "world"), line.words.map { it.text })
        assertEquals(1_500L, line.words[1].startMs)
        assertEquals(2_100L, line.words[1].endMs)
    }

    @Test
    fun parseEnhancedLrc_decodesHtmlEntitiesInWordsAndPlainLines() {
        val raw = """
            [00:01.00]<00:01.00>Don&#x27;t <00:01.50>stop &amp; <00:02.00>go
            [00:03.00]&quot;Plain&quot; &amp; simple
        """.trimIndent()

        val entries = parseEnhancedLrc(raw)
        assertEquals(2, entries.size)
        assertEquals("Don't stop & go", entries[0].text)
        assertEquals("\"Plain\" & simple", entries[1].text)
        assertTrue(entries[1].words.isEmpty())
    }

    @Test
    fun parseEnhancedLrc_attachesWordSyncedAndPlainBackgroundRows() {
        val raw = """
            [00:01.00]<00:01.00>Lead <00:01.50>line
            [bg:<00:01.60>oh <00:01.90>yeah]
            [00:03.00]<00:03.00>Second <00:03.50>line
            [bg:ooh]
            [bg:aah]
        """.trimIndent()

        val entries = parseEnhancedLrc(raw)
        assertEquals(2, entries.size)
        val firstBg = entries[0].background!!
        assertEquals(1_600L, firstBg.time)
        assertEquals("oh yeah", firstBg.text)
        assertTrue(firstBg.isWordSynced)
        assertEquals(listOf("oh", "yeah"), firstBg.words.map { it.text })

        val secondBg = entries[1].background!!
        assertEquals(3_000L, secondBg.time)
        assertEquals("ooh aah", secondBg.text)
        assertFalse(secondBg.isWordSynced)
    }

    @Test
    fun parseEnhancedLrc_handlesRightAlignmentAndVoiceTags() {
        val raw = """
            [00:01.00]<R>v1:<00:01.00>Right <00:01.50>first
            [00:02.00]v2:<00:02.00>Voice <00:02.40>two
            [00:03.00]v1:<00:03.00>Voice <00:03.40>one
        """.trimIndent()

        val entries = parseEnhancedLrc(raw)
        assertEquals(3, entries.size)
        assertEquals("Right first", entries[0].text)
        assertEquals(LyricAlignment.End, entries[0].alignment)
        assertEquals("Voice two", entries[1].text)
        assertEquals(LyricAlignment.End, entries[1].alignment)
        assertEquals("Voice one", entries[2].text)
        assertEquals(LyricAlignment.Start, entries[2].alignment)
    }

    @Test
    fun parseEnhancedLrc_returnsEmptyWhenNoLineHasWordStamps() {
        val standard = """
            [00:01.00]Line one
            [00:02.00]Line two
        """.trimIndent()
        assertTrue(parseEnhancedLrc(standard).isEmpty())
    }

    // --- Karaoke LRC parsing ---

    @Test
    fun parseKaraokeLrc_parsesNetEaseYrc() {
        val yrc = "[1000,2000](1000,500,0)Hel(1500,500,0)lo (2000,1000,0)world"

        val entries = parseKaraokeLrc(yrc)
        assertEquals(1, entries.size)
        val line = entries.single()
        assertEquals(1_000L, line.time)
        assertEquals(3_000L, line.sungUntilMs)
        assertEquals("Hello world", line.text)
        assertEquals(listOf("Hello", "world"), line.words.map { it.text })
        assertEquals(
            listOf(
                LyricSyllable(1_000L, 1_500L, 0, 3),
                LyricSyllable(1_500L, 2_000L, 3, 5),
            ),
            line.words[0].syllables,
        )
    }

    @Test
    fun parseKaraokeLrc_parsesQqQrc() {
        val qrc = "[1000,2000]Hel(1000,500,0)lo (1500,500,0)world(2000,1000,0)"

        val entries = parseKaraokeLrc(qrc)
        assertEquals(1, entries.size)
        val line = entries.single()
        assertEquals(1_000L, line.time)
        assertEquals(3_000L, line.sungUntilMs)
        assertEquals("Hello world", line.text)
        assertEquals(listOf("Hello", "world"), line.words.map { it.text })
        assertEquals(1_000L, line.words[0].startMs)
        assertEquals(2_000L, line.words[0].endMs)
        assertEquals(2_000L, line.words[1].startMs)
        assertEquals(3_000L, line.words[1].endMs)
    }

    @Test
    fun parseKaraokeLrc_unwrapsXmlLyricContentAttribute() {
        val xml = """
            <?xml version="1.0" encoding="utf-8"?>
            <QrcInfos>
              <Lyric_1 LyricType="1" LyricContent="[1000,2000]Rock (1000,500,0)&amp; (1500,500,0)roll(2000,1000,0)"/>
            </QrcInfos>
        """.trimIndent()

        val entries = parseKaraokeLrc(xml)
        assertEquals(1, entries.size)
        val line = entries.single()
        assertEquals("Rock & roll", line.text)
        assertEquals(listOf("Rock", "&", "roll"), line.words.map { it.text })
        assertEquals(3_000L, line.sungUntilMs)
    }

    @Test
    fun looksLikeKaraokeLrc_distinguishesKaraokeFromStandardLrcAndPlain() {
        assertTrue(looksLikeKaraokeLrc("[1000,2000](1000,500,0)Hi"))
        assertTrue(looksLikeKaraokeLrc("[1000,2000]Hi(1000,500,0)"))
        assertTrue(looksLikeKaraokeLrc("""<Lyric_1 LyricContent="[0,1000]Hi(0,500)"/>"""))
        assertFalse(looksLikeKaraokeLrc("[00:01.00]Standard line"))
        assertFalse(looksLikeKaraokeLrc("Just plain lyrics"))
    }

    // --- parseAnyLyrics envelope & fallback ---

    @Test
    fun parseAnyLyrics_stripsBomAndMarkdownCodeFence() {
        val raw = "\uFEFF```lrc\n[00:01.00]First\n[00:02.00]Second\n```"

        val entries = parseAnyLyrics(raw)
        assertEquals(listOf(1_000L, 2_000L), entries.map { it.time })
        assertEquals(listOf("First", "Second"), entries.map { it.text })
    }

    @Test
    fun parseAnyLyrics_unwrapsNestedJsonDataTtmlAndRejectsErrorEnvelopes() {
        val nestedTtml = """
            {"data":{"ttml":"<tt><body><div><p begin=\"0s\" end=\"2s\"><span begin=\"0s\" end=\"1s\">Hi</span></p></div></body></tt>"}}
        """.trimIndent()
        val entries = parseAnyLyrics(nestedTtml)
        assertEquals(1, entries.size)
        assertEquals("Hi", entries[0].text)
        assertTrue(entries[0].isWordSynced)

        val stringified = """{"data":"{\"lyrics\":\"[00:05.00]Nested\"}"}"""
        assertEquals(5_000L, parseAnyLyrics(stringified).single().time)

        assertTrue(parseAnyLyrics("""{"isError":true,"lyrics":"Ignored"}""").isEmpty())
        assertTrue(parseAnyLyrics("""{"ok":false,"lyrics":"Ignored"}""").isEmpty())
        assertTrue(parseAnyLyrics("""{"error":"not found","lyrics":"Ignored"}""").isEmpty())
    }

    @Test
    fun parseAnyLyrics_unescapesHtmlEscapedTtml() {
        val escaped = "&lt;tt&gt;&lt;body&gt;&lt;div&gt;" +
            "&lt;p begin=&quot;1s&quot; end=&quot;2s&quot;&gt;" +
            "&lt;span begin=&quot;1s&quot; end=&quot;2s&quot;&gt;Don&#39;t&lt;/span&gt;" +
            "&lt;/p&gt;&lt;/div&gt;&lt;/body&gt;&lt;/tt&gt;"

        val entries = parseAnyLyrics(escaped)
        assertEquals(1, entries.size)
        assertEquals(1_000L, entries[0].time)
        assertEquals("Don't", entries[0].text)
        assertTrue(entries[0].isWordSynced)
    }

    @Test
    fun parseAnyLyrics_fallsBackToStandardLrcAndAppliesBlankTrailingTimestamp() {
        val lrc = """
            [00:01.00][00:05.00]Chorus
            [00:03.00]Verse
            [00:07.50]
        """.trimIndent()

        val entries = parseAnyLyrics(lrc)
        assertEquals(3, entries.size)
        assertEquals(listOf(1_000L, 3_000L, 5_000L), entries.map { it.time })
        assertEquals(listOf("Chorus", "Verse", "Chorus"), entries.map { it.text })
        assertEquals(7_500L, entries.last().sungUntilMs)
    }

    @Test
    fun parseAnyLyrics_fallsBackToPlainTextDroppingMetaTagsAndErrors() {
        val plain = """
            [ar:Artist]
            [ti:Title]

            First line
            Second &amp; third
        """.trimIndent()

        val entries = parseAnyLyrics(plain)
        assertEquals(listOf(0L, 0L), entries.map { it.time })
        assertEquals(listOf("First line", "Second & third"), entries.map { it.text })

        assertTrue(parseAnyLyrics("Lyrics not found").isEmpty())
    }

    @Test
    fun parseAnyLyrics_splitsTrailingParenthesisBackgroundVocals() {
        val plain = parseAnyLyrics("Hold on (don't let go)\nStay (with (me))\n(Only backing)\nWait (...)")
        assertEquals(4, plain.size)
        assertEquals("Hold on", plain[0].text)
        assertEquals("(don't let go)", plain[0].background?.text)
        assertEquals("Stay", plain[1].text)
        assertEquals("(with (me))", plain[1].background?.text)
        assertEquals("(Only backing)", plain[2].text)
        assertNull(plain[2].background)
        assertEquals("Wait (...)", plain[3].text)
        assertNull(plain[3].background)

        val wordSynced = parseAnyLyrics("[00:01.00]<00:01.00>Hold <00:01.40>on <00:01.80>(ooh <00:02.10>yeah)")
        assertEquals(1, wordSynced.size)
        assertEquals("Hold on", wordSynced[0].text)
        assertEquals(listOf("Hold", "on"), wordSynced[0].words.map { it.text })
        val bg = wordSynced[0].background!!
        assertEquals(1_800L, bg.time)
        assertEquals("(ooh yeah)", bg.text)
        assertEquals(listOf("(ooh", "yeah)"), bg.words.map { it.text })
    }

    @Test
    fun parseAnyLyrics_returnsEmptyForNonTtmlXmlAndBlankInput() {
        assertTrue(parseAnyLyrics("").isEmpty())
        assertTrue(parseAnyLyrics("   \uFEFF  ").isEmpty())
        assertTrue(parseAnyLyrics("<html><body>Error</body></html>").isEmpty())
    }

    // --- Sync tier detection ---

    @Test
    fun detectSyncTier_classifiesEmptyAndBlankAsNone() {
        assertEquals(SyncTier.NONE, detectSyncTier(""))
        assertEquals(SyncTier.NONE, detectSyncTier("   "))
        assertEquals(SyncTier.NONE, detectSyncTier(emptyList()))
        assertEquals(SyncTier.NONE, detectSyncTier(listOf(LyricsEntry.HEAD_LYRICS_ENTRY)))
    }

    @Test
    fun detectSyncTier_classifiesPlainAndGeniusSectionHeadersAsPlain() {
        assertEquals(SyncTier.PLAIN, detectSyncTier("Line one\nLine two"))
        val genius = """
            [Verse 1]
            Dancing in the dark
            [Chorus]
            Sing along tonight
        """.trimIndent()
        assertEquals(SyncTier.PLAIN, detectSyncTier(genius))
        assertEquals(SyncTier.PLAIN, detectSyncTier("[00:00.00]At zero only"))
    }

    @Test
    fun detectSyncTier_classifiesStandardLrcAndLineTtmlAsLine() {
        assertEquals(SyncTier.LINE, detectSyncTier("[00:05.00]Hello\n[00:10.00]World"))
        assertEquals(
            SyncTier.LINE,
            detectSyncTier("""<tt><body><div><p begin="2s" end="4s">Line</p></div></body></tt>"""),
        )
    }

    @Test
    fun detectSyncTier_classifiesWordSyncedFormatsAsWord() {
        assertEquals(SyncTier.WORD, detectSyncTier("[00:01.00]<00:01.00>Hi <00:01.50>there"))
        assertEquals(SyncTier.WORD, detectSyncTier("[1000,2000](1000,500,0)Hi (1500,500,0)there"))
        assertEquals(
            SyncTier.WORD,
            detectSyncTier("""<tt><body><div><p begin="1s" end="2s"><span begin="1s" end="2s">Hi</span></p></div></body></tt>"""),
        )
        assertEquals(
            SyncTier.WORD,
            detectSyncTier(listOf(LyricsEntry(0L, "Hi", words = listOf(LyricWord(0L, 500L, "Hi"))))),
        )
    }

    // --- Reveal & syllable math ---

    @Test
    fun lyricWordCharsSungAt_handlesBoundariesAndLinearProgress() {
        val word = LyricWord(1_000L, 2_000L, "Wave")
        assertEquals(0f, word.charsSungAt(500L), 0.001f)
        assertEquals(0f, word.charsSungAt(1_000L), 0.001f)
        assertEquals(1f, word.charsSungAt(1_250L), 0.001f)
        assertEquals(2f, word.charsSungAt(1_500L), 0.001f)
        assertEquals(4f, word.charsSungAt(2_000L), 0.001f)
        assertEquals(4f, word.charsSungAt(3_000L), 0.001f)
    }

    @Test
    fun lyricWordCharsSungAt_handlesSyllablesAndInterSyllableGaps() {
        val word = LyricWord(
            startMs = 1_000L,
            endMs = 2_000L,
            text = "Hello",
            syllables = listOf(
                LyricSyllable(1_000L, 1_200L, 0, 2),
                LyricSyllable(1_600L, 2_000L, 2, 5),
            ),
        )
        assertEquals(1f, word.charsSungAt(1_100L), 0.001f)
        assertEquals(2f, word.charsSungAt(1_200L), 0.001f)
        assertEquals(2f, word.charsSungAt(1_400L), 0.001f)
        assertEquals(3.5f, word.charsSungAt(1_800L), 0.001f)
        assertEquals(5f, word.charsSungAt(2_000L), 0.001f)
    }

    @Test
    fun lyricWordCharsSungAt_handlesZeroDurationWordWithoutDivisionByZero() {
        val instant = LyricWord(1_000L, 1_000L, "Go")
        assertEquals(0f, instant.charsSungAt(999L), 0.001f)
        assertEquals(0f, instant.charsSungAt(1_000L), 0.001f)
        assertEquals(2f, instant.charsSungAt(1_001L), 0.001f)
    }

    @Test
    fun lyricsEntryRevealedChars_handlesLineSyncedAndWordSyncedWithPauseAndRepeats() {
        val lineOnly = LyricsEntry(2_000L, "Hello")
        assertEquals(0f, lineOnly.revealedChars(1_999L), 0.001f)
        assertEquals(5f, lineOnly.revealedChars(2_000L), 0.001f)
        assertEquals(5f, lineOnly.revealedChars(4_000L), 0.001f)

        val wordLine = LyricsEntry(
            time = 1_000L,
            text = "go go",
            words = listOf(
                LyricWord(1_000L, 1_500L, "go"),
                LyricWord(2_000L, 2_500L, "go"),
            ),
        )
        assertEquals(0f, wordLine.revealedChars(500L), 0.001f)
        assertEquals(1f, wordLine.revealedChars(1_250L), 0.001f)
        assertEquals(2f, wordLine.revealedChars(1_500L), 0.001f)
        assertEquals(2.5f, wordLine.revealedChars(1_750L), 0.001f)
        assertEquals(3f, wordLine.revealedChars(2_000L), 0.001f)
        assertEquals(4f, wordLine.revealedChars(2_250L), 0.001f)
        assertEquals(5f, wordLine.revealedChars(2_500L), 0.001f)
        assertEquals(5f, wordLine.revealedChars(9_000L), 0.001f)
    }

    @Test
    fun lyricsEntryEndMsAndSyllableNormalization_handleBackgroundAndEdgeCases() {
        val entry = LyricsEntry(
            time = 1_000L,
            text = "Lead",
            words = listOf(LyricWord(1_000L, 2_000L, "Lead")),
            background = LyricsEntry(
                time = 1_800L,
                text = "echo",
                words = listOf(LyricWord(1_800L, 3_500L, "echo")),
            ),
        )
        assertEquals(3_500L, entry.endMs)

        assertTrue(LyricSyllable.normalized(listOf(LyricSyllable(0L, 500L, 0, 4)), 4).isEmpty())
        assertEquals(
            listOf(
                LyricSyllable(0L, 400L, 0, 2),
                LyricSyllable(400L, 800L, 2, 5),
            ),
            LyricSyllable.normalized(
                listOf(
                    LyricSyllable(400L, 800L, 2, 99),
                    LyricSyllable(0L, 400L, 1, 2),
                    LyricSyllable(0L, 100L, 3, 3),
                ),
                length = 5,
            ),
        )
    }
}
