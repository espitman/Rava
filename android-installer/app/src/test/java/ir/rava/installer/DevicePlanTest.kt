package ir.rava.installer

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class DevicePlanTest {
    private val screen =
        Screen(
            1,
            listOf("Results"),
            listOf(
                Control("Tap", "Details", "0 0 90 60"),
                Control("Search", "Search", "10 60 90 90"),
            ),
        )

    @Test
    fun onlyLauncherPackageNames() {
        assertTrue(DevicePlan.validTarget("com.example.viewer"))
        listOf("", "http://example.org", "com.foo/.Activity", "x;rm", "a.b\n").forEach {
            assertFalse(DevicePlan.validTarget(it))
        }
    }

    @Test
    fun acceptsOnlyVisibleControls() {
        assertEquals(DevicePlan.Step(0, ""), DevicePlan.parse("""{"index":0}""", screen))
        assertEquals(
            DevicePlan.Step(1, "tea"),
            DevicePlan.parse("""{"index":1,"value":"tea"}""", screen),
        )
        assertEquals(DevicePlan.Answer("done"), DevicePlan.parse("""{"answer":"done"}""", screen))
        listOf(
                """{"index":-1}""",
                """{"index":2}""",
                """{"index":0,"value":"extra"}""",
                """{"index":1}""",
                """{"index":"0"}""",
                """{"index":1,"value":"a\nb"}""",
                """{"answer":"done","index":1}""",
                """{"command":"shell"}""",
            )
            .forEach { assertThrows(Exception::class.java) { DevicePlan.parse(it, screen) } }
    }

    @Test
    fun deviceThreadsAreEphemeralAndReadOnly() {
        val params =
            JSONObject(CodexConversationProtocol.threadStartRequest("/tmp", "model", true))
                .getJSONObject("params")
        assertTrue(params.getBoolean("ephemeral"))
        assertEquals("read-only", params.getString("sandbox"))
        assertEquals("never", params.getString("approvalPolicy"))
        assertFalse(
            JSONObject(CodexConversationProtocol.threadStartRequest("/tmp", "model"))
                .getJSONObject("params")
                .getBoolean("ephemeral")
        )
    }
}
