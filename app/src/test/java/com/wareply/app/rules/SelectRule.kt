package com.wareply.app.rules

import java.time.LocalDateTime
import kotlin.random.Random

/** The rule [RuleEngine.decide] picks, for tests that do not look at the reason. */
internal fun RuleEngine.select(
    rules: List<Rule>,
    chat: Conversation,
    body: String,
    now: LocalDateTime,
    nowMillis: Long,
    history: ReplyHistory,
    phone: Set<PhoneState> = emptySet(),
    random: Random = Random.Default,
): Rule? = decide(rules, chat, body, now, nowMillis, history, phone, random).first
