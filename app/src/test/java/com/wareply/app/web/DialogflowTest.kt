package com.wareply.app.web

import com.wareply.app.rules.Backup
import com.wareply.app.rules.Rule
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.KeyPairGenerator
import java.security.Signature
import java.util.Base64

class DialogflowTest {
    @Test fun tokenCacheRejectsLateResultsAndSeparatesKeysForTheSameEmail() {
        val cache = DialogflowTokens()
        val old = Dialogflow.Account("account@example.test", "old fixture key", "project")
        val replacement = Dialogflow.Account(old.email, "new fixture key", old.projectId)
        val initial = cache.generation()
        assertTrue(cache.save(old, initial, "old token", 1000L))
        assertEquals("old token", cache.find(old, initial, 1L))
        assertNull(cache.find(replacement, initial, 1L))

        cache.forget()
        val current = cache.generation()
        assertTrue(cache.save(replacement, current, "new token", 1000L))
        assertFalse(cache.save(old, initial, "late token", 1000L))
        cache.reject(initial, "old token")
        assertEquals("new token", cache.find(replacement, current, 1L))
        assertNull(cache.find(old, current, 1L))
    }

    private val pair = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()

    private fun pem(): String =
        "-----BEGIN PRIVATE KEY-----\n" +
            Base64.getMimeEncoder(64, "\n".toByteArray()).encodeToString(pair.private.encoded) +
            "\n-----END PRIVATE KEY-----\n"

    private fun file(
        type: String = "service_account",
        email: String = "bot@my-project-123.iam.gserviceaccount.com",
        project: String = "my-project-123",
        key: String = pem(),
    ): String = buildJsonObject {
        put("type", type)
        put("project_id", project)
        put("private_key_id", "abc")
        put("private_key", key)
        put("client_email", email)
        put("token_uri", "https://evil.example/token")
    }.toString()

    @Test fun `a service account file is read and the token address in it is ignored`() {
        val account = Dialogflow.parseAccount(file())!!
        assertEquals("bot@my-project-123.iam.gserviceaccount.com", account.email)
        assertEquals("my-project-123", account.projectId)
        assertEquals("https://oauth2.googleapis.com/token", Dialogflow.TOKEN_URL)
        assertFalse("the key is never in the text form", account.toString().contains("PRIVATE"))
    }

    @Test fun `files that are not usable service accounts are refused`() {
        assertNull(Dialogflow.parseAccount("not json"))
        assertNull(Dialogflow.parseAccount("[]"))
        assertNull(Dialogflow.parseAccount(file(type = "authorized_user")))
        assertNull(Dialogflow.parseAccount(file(email = "nobody")))
        assertNull(Dialogflow.parseAccount(file(project = "../x")))
        assertNull(Dialogflow.parseAccount(file(project = "UPPER-case-1")))
        assertNull(Dialogflow.parseAccount(file(key = "-----BEGIN PRIVATE KEY-----\n!!!\n-----END PRIVATE KEY-----")))
        assertNull(Dialogflow.parseAccount(file(key = "plain text")))
        assertNull(Dialogflow.parseAccount(file() + " ".repeat(Dialogflow.MAX_FILE)))
    }

    @Test fun `the stored form reads back to the same account`() {
        val account = Dialogflow.parseAccount(file())!!
        val back = Dialogflow.parseAccount(Dialogflow.encode(account))!!
        assertEquals(account.email, back.email)
        assertEquals(account.projectId, back.projectId)
        assertEquals(account.privateKey, back.privateKey)
    }

    @Test fun `the sign in assertion is a correct RS256 token for the fixed address and scope`() {
        val account = Dialogflow.parseAccount(file())!!
        val jwt = Dialogflow.assertion(account, 1_000_000L)!!
        val (header, claims, signature) = jwt.split('.')
        val decoder = Base64.getUrlDecoder()
        assertEquals("""{"alg":"RS256","typ":"JWT"}""", String(decoder.decode(header)))
        val body = Json.parseToJsonElement(String(decoder.decode(claims))).jsonObject
        assertEquals(account.email, body["iss"]!!.jsonPrimitive.content)
        assertEquals(Dialogflow.SCOPE, body["scope"]!!.jsonPrimitive.content)
        assertEquals(Dialogflow.TOKEN_URL, body["aud"]!!.jsonPrimitive.content)
        assertEquals(1_000_000L, body["iat"]!!.jsonPrimitive.content.toLong())
        assertEquals(1_003_600L, body["exp"]!!.jsonPrimitive.content.toLong())
        val verifier = Signature.getInstance("SHA256withRSA").apply {
            initVerify(pair.public)
            update("$header.$claims".toByteArray())
        }
        assertTrue("signed by the account key", verifier.verify(decoder.decode(signature)))
        assertFalse("URL safe, no padding", jwt.any { it == '+' || it == '/' || it == '=' })
    }

    @Test fun `the sign in request is a form with the assertion`() {
        val body = Dialogflow.tokenRequest("a.b.c")
        assertEquals("grant_type=urn%3Aietf%3Aparams%3Aoauth%3Agrant-type%3Ajwt-bearer&assertion=a.b.c", body)
    }

    @Test fun `a token answer is read and odd ones are not`() {
        assertEquals("ya29.token" to 3600L, Dialogflow.parseToken("""{"access_token":"ya29.token","expires_in":3600,"token_type":"Bearer"}"""))
        assertEquals(60L, Dialogflow.parseToken("""{"access_token":"t","expires_in":1}""")!!.second)
        assertEquals(3600L, Dialogflow.parseToken("""{"access_token":"t","expires_in":999999}""")!!.second)
        assertNull(Dialogflow.parseToken("""{"access_token":"has space"}"""))
        assertNull(Dialogflow.parseToken("""{"access_token":5}"""))
        assertNull(Dialogflow.parseToken("""{}"""))
        assertNull(Dialogflow.parseToken("nope"))
    }

    @Test fun `a session is one short hashed id per chat`() {
        val a = Dialogflow.sessionId("d:+972501234567")
        assertEquals(a, Dialogflow.sessionId("d:+972501234567"))
        assertTrue(a != Dialogflow.sessionId("d:+972501234568"))
        assertTrue("within the 36 allowed", a.length <= 36)
        assertFalse(a.contains("972"))
        assertTrue(a.all { it.isLetterOrDigit() })
    }

    @Test fun `the question goes to the project of the account over https`() {
        val account = Dialogflow.parseAccount(file())!!
        assertEquals(
            "https://dialogflow.googleapis.com/v2/projects/my-project-123/agent/sessions/wa1:detectIntent",
            Dialogflow.detectUrl(account, "wa1"),
        )
        val body = Json.parseToJsonElement(Dialogflow.requestBody("  hello  ", " he ")).jsonObject
        val text = body["queryInput"]!!.jsonObject["text"]!!.jsonObject
        assertEquals("hello", text["text"]!!.jsonPrimitive.content)
        assertEquals("he", text["languageCode"]!!.jsonPrimitive.content)
    }

    @Test fun `a long question is cut to 256 characters without splitting one`() {
        val long = "\uD83D\uDE00".repeat(300)
        val body = Json.parseToJsonElement(Dialogflow.requestBody(long, "en")).jsonObject
        val text = body["queryInput"]!!.jsonObject["text"]!!.jsonObject["text"]!!.jsonPrimitive.content
        assertEquals(256, text.codePointCount(0, text.length))
        assertEquals(512, text.length)
        val blank = Json.parseToJsonElement(Dialogflow.requestBody("x", "")).jsonObject
        assertEquals("en", blank["queryInput"]!!.jsonObject["text"]!!.jsonObject["languageCode"]!!.jsonPrimitive.content)
    }

    @Test fun `the agent text is the reply and anything else is no reply`() {
        assertEquals("We open at 9", Dialogflow.parseAnswer("""{"queryResult":{"fulfillmentText":" We open at 9 ","intent":{}}}"""))
        assertNull(Dialogflow.parseAnswer("""{"queryResult":{"fulfillmentText":""}}"""))
        assertNull(Dialogflow.parseAnswer("""{"queryResult":{"fulfillmentText":"  "}}"""))
        assertNull(Dialogflow.parseAnswer("""{"queryResult":{"fulfillmentText":3}}"""))
        assertNull(Dialogflow.parseAnswer("""{"queryResult":{}}"""))
        assertNull(Dialogflow.parseAnswer("""{"fulfillmentText":"x"}"""))
        assertNull(Dialogflow.parseAnswer("[]"))
        assertNull(Dialogflow.parseAnswer("junk"))
        assertNull(Dialogflow.parseAnswer("""{"queryResult":{"fulfillmentText":"bad\u0000text"}}"""))
    }

    @Test fun `failures are explained in terms the user can act on`() {
        assertNull(Dialogflow.problem(Dialogflow.Probe(200, "ok")))
        assertEquals(Dialogflow.Problem.ANSWER, Dialogflow.problem(Dialogflow.Probe(200, null)))
        assertEquals(Dialogflow.Problem.FILE, Dialogflow.problem(Dialogflow.Probe(null, null, signInFailed = true)))
        assertEquals(Dialogflow.Problem.OFFLINE, Dialogflow.problem(Dialogflow.Probe(null, null)))
        assertEquals(Dialogflow.Problem.ACCESS, Dialogflow.problem(Dialogflow.Probe(403, null)))
        assertEquals(Dialogflow.Problem.ACCESS, Dialogflow.problem(Dialogflow.Probe(401, null)))
        assertEquals(Dialogflow.Problem.AGENT, Dialogflow.problem(Dialogflow.Probe(404, null)))
        assertEquals(Dialogflow.Problem.AGENT, Dialogflow.problem(Dialogflow.Probe(400, null)))
        assertEquals(Dialogflow.Problem.LIMIT, Dialogflow.problem(Dialogflow.Probe(429, null)))
        assertEquals(Dialogflow.Problem.SERVER, Dialogflow.problem(Dialogflow.Probe(503, null)))
    }

    @Test fun `language codes are checked`() {
        listOf("en", "he", "ar", "pt-BR", "zh-CN", "haw").forEach { assertTrue(it, Dialogflow.validLanguage(it)) }
        listOf("", "e", "english", "en_US", "en-", "en us", "../").forEach { assertFalse(it, Dialogflow.validLanguage(it)) }
    }

    @Test fun `the Dialogflow source is part of the rule's online sources`() {
        val rule = Rule(id = "r", dialogflow = true)
        assertTrue(WebReply.Source.DIALOGFLOW.hasSettings(rule))
        assertFalse(WebReply.Source.DIALOGFLOW.hasSettings(Rule(id = "r")))
        assertEquals(rule.copy(dialogflow = false), WebReply.Source.DIALOGFLOW.removeFrom(rule))
    }

    @Test fun `an imported backup never switches Dialogflow on`() {
        assertFalse(Backup.withoutNetwork(Rule(id = "r", dialogflow = true)).dialogflow)
    }
}
