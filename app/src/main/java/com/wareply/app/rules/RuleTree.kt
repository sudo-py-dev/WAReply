// Parent and follow-up relations between rules, kept in one flat list.
package com.wareply.app.rules

object RuleTree {
    /** Nesting level: 0 for a top-level rule, 1 for its follow-ups, and so on. Null if broken. */
    fun depth(rules: List<Rule>, rule: Rule): Int? {
        val byId = rules.associateBy { it.id }
        var current = rule
        var level = 0
        val seen = mutableSetOf(rule.id)
        while (true) {
            val parentId = current.parentId ?: return level
            val parent = byId[parentId] ?: return null
            if (!seen.add(parent.id)) return null
            level++
            current = parent
        }
    }

    /** Keeps only rules that reach a top-level rule within the allowed nesting. */
    fun connected(rules: List<Rule>): List<Rule> = rules.filter { rule ->
        depth(rules, rule)?.let { it <= Rule.MAX_DEPTH } == true
    }

    fun children(rules: List<Rule>, parentId: String?): List<Rule> = rules.filter { it.parentId == parentId }

    /** The rule and every follow-up below it. */
    fun family(rules: List<Rule>, id: String): Set<String> {
        val result = mutableSetOf(id)
        var frontier = setOf(id)
        while (frontier.isNotEmpty()) {
            frontier = rules.filter { it.parentId in frontier && it.id !in result }.map { it.id }.toSet()
            result += frontier
        }
        return result
    }

    /** Moves a rule up or down among the rules that share its parent. */
    fun move(rules: List<Rule>, id: String, offset: Int): List<Rule> {
        val rule = rules.firstOrNull { it.id == id } ?: return rules
        val siblings = children(rules, rule.parentId)
        val target = siblings.getOrNull(siblings.indexOf(rule) + offset) ?: return rules
        val from = rules.indexOf(rule)
        val to = rules.indexOf(target)
        return rules.toMutableList().apply {
            set(from, target)
            set(to, rule)
        }
    }
}
