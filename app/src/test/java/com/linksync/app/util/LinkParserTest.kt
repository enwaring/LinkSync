package com.linksync.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class LinkParserTest {

    @Test
    fun `extracts douyin author, whitespace-stripped title, and clean url`() {
        val raw = "3.56 复制打开抖音，看看【Buzhidaochisha_的作品】楼道灯终于修好了 来听这首振奋一下精神 # 楼道唱歌 https://v.douyin.com/2nhMEl7Kb5g/ ufO:/"
        val result = LinkParser.parse(raw)
        assertNotNull(result)
        assertEquals("https://v.douyin.com/2nhMEl7Kb5g/", result?.url)
        assertEquals(LinkParser.PLATFORM_DOUYIN, result?.platform)
        assertEquals("Buzhidaochisha_", result?.author)
        assertEquals("楼道灯终于修好了来听这首振奋一下精神#楼道唱歌", result?.title)
    }

    @Test
    fun `extracts xiaohongshu short link and whitespace-stripped title`() {
        val raw = "我在冬天 过夏天 https://xhslink.com/o/3vlClZbk6KZ 复制内容后去【小红书】瞅瞅~"
        val result = LinkParser.parse(raw)
        assertNotNull(result)
        assertEquals("https://xhslink.com/o/3vlClZbk6KZ", result?.url)
        assertEquals(LinkParser.PLATFORM_XHS, result?.platform)
        assertEquals("我在冬天过夏天", result?.title)
    }

    @Test
    fun `detects xiaohongshu full domain`() {
        val raw = "https://www.xiaohongshu.com/explore/65abc123"
        val result = LinkParser.parse(raw)
        assertNotNull(result)
        assertEquals(LinkParser.PLATFORM_XHS, result?.platform)
    }

    @Test
    fun `detects iesdouyin domain`() {
        val raw = "https://www.iesdouyin.com/share/video/1234567890/"
        val result = LinkParser.parse(raw)
        assertNotNull(result)
        assertEquals(LinkParser.PLATFORM_DOUYIN, result?.platform)
    }

    @Test
    fun `strips trailing punctuation from url`() {
        val raw = "看看这个视频：https://example.com/video/12345。"
        val result = LinkParser.parse(raw)
        assertNotNull(result)
        assertEquals("https://example.com/video/12345", result?.url)
        assertEquals(LinkParser.PLATFORM_OTHER, result?.platform)
    }

    @Test
    fun `returns null when no url present`() {
        assertNull(LinkParser.parse("这是一段没有链接的普通文本"))
        assertNull(LinkParser.parse("   "))
        assertNull(LinkParser.parse(null))
    }
}
