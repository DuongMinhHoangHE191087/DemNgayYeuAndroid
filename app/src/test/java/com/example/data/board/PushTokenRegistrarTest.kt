package com.example.data.board

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PushTokenRegistrarTest {

    private class Call(val uid: String, val docId: String, val data: Map<String, Any>)

    private val calls = mutableListOf<Call>()
    private val registrar = PushTokenRegistrar(
        write = { uid, docId, data -> calls += Call(uid, docId, data) },
        serverTimestamp = { "TS" },
    )

    @Test
    fun docId_isDeterministic_32LowerHex_andDiffersPerToken() {
        val a = PushTokenRegistrar.docId("token-a")
        assertEquals(a, PushTokenRegistrar.docId("token-a"))
        assertEquals(32, a.length)
        assertTrue(a.all { it in '0'..'9' || it in 'a'..'f' })
        assertNotEquals(a, PushTokenRegistrar.docId("token-b"))
    }

    @Test
    fun docId_isSha256PrefixOfToken() {
        // sha256("abc") = ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad
        assertEquals("ba7816bf8f01cfea414140de5dae2223", PushTokenRegistrar.docId("abc"))
    }

    @Test
    fun register_writesPayloadWithExactKeys() = runBlocking {
        registrar.register("uid1", "tok")
        assertEquals(1, calls.size)
        val c = calls.single()
        assertEquals("uid1", c.uid)
        assertEquals(PushTokenRegistrar.docId("tok"), c.docId)
        assertEquals(setOf("token", "platform", "updatedAt"), c.data.keys)
        assertEquals("tok", c.data["token"])
        assertEquals("android", c.data["platform"])
        assertEquals("TS", c.data["updatedAt"])
    }

    @Test
    fun register_blankInput_doesNotWrite() = runBlocking {
        registrar.register("", "tok")
        registrar.register("  ", "tok")
        registrar.register("uid1", "")
        registrar.register("uid1", " ")
        assertTrue(calls.isEmpty())
    }
}
