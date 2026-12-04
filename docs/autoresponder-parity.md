# AutoResponder for WA parity checklist

The reference is AutoResponder for WA. The checklist uses the vendor’s public feature list and WAReply’s source and tests. An equivalent feature in source is a starting point for comparison. Exact matching thresholds, notification handling, and other undocumented details require running the same cases in both apps.

- [AutoResponder feature and plan comparison](https://www.autoresponder.ai/pricing)
- [AutoResponder for WA listing](https://play.google.com/store/apps/details?id=tkstudio.autoresponderforwa)
- [AutoResponder FAQ](https://www.autoresponder.ai/faq)
- [AutoResponder general settings](https://www.autoresponder.ai/post/the-general-settings-of-autoresponder-explained)
- [AutoResponder rule priority](https://www.autoresponder.ai/post/reorder-autoresponder-rules-to-change-their-priorities)

## 1. Verify the core reply flow

- [ ] **Delivery and setup.** Grant notification access, enable replies, and exercise WhatsApp and WhatsApp Business separately. Verify an eligible notification replies once, disabling the master switch stops replies, and a notification without a reply action is explained in the log. The isolated fake chat covers WAReply’s notification-to-reply path.
- [ ] **Matching and rule order.** Cover catch-all, exact, similarity, wildcard, regex, and welcome rules. WAReply also supports contains, starts with, and ends with. Compare punctuation, combining marks, case, spacing, whole-message boundaries, similarity thresholds, and the first eligible rule when several rules match. See `RuleEngineTest` and the phone suite.
  - Include an exact rule below a catch-all. WAReply follows the list for top-level rules. The reference documents special priority for exact rules over catch-alls made with its All button.
- [ ] **Reply contents.** Exercise one reply, every reply in order, exactly one random reply, multiline text, built-in substitutions, and regex captures. The rule editor keeps reply composition, placeholders, and send mode together. User-defined answer replacements remain a gap.
- [ ] **Contacts and exceptions.** Exercise direct chats, groups, saved contacts, unknown numbers, allow and ignore lists, and an exception above a catch-all. Compare how each messenger supplies names and phone numbers on a real device.
- [ ] **Timing and follow-ups.** Verify active days, overnight hours, fixed and ranged delays, pause expiry, once-per-chat fallthrough, and an expired menu choice. Test more than one chat so history and follow-up state are isolated. For delayed replies, also check Send now, Cancel, and cancellation by a later rule.

## 2. Verify integrations and management

- [ ] **Web, AI, and Sheets.** In the GitHub build, verify that a configured source produces a reply and a failed or empty answer uses the written replies. When several sources are configured, exercise web first, then ready AI, then Sheets as eligible sources. The editor shows the order and keeps existing configurations visible when opened. See `WebReplyTest`, `AiReplyTest`, and `SheetReplyTest` for parsing and configuration coverage. Provider-level delivery needs controlled endpoints and test credentials. Dialogflow ES and dedicated Gemini setup remain open.
- [ ] **Tasker and MacroDroid.** Verify authenticated enable, disable, and toggle. WAReply accepts these commands through intents. Plugin discovery, triggering automation from an incoming message, and waiting for an external reply remain open.
- [ ] **Notifications and device conditions.** WAReply offers waiting-reply notifications. The reference can also raise a priority notification after a specific rule answers and limit replies by driving status, screen state, charging, silent mode, and Do Not Disturb. These remain open. WAReply’s follow-up window covers a specific parent in the same chat. Compare it to the reference’s more general previous-rule timeout.
- [ ] **Global settings.** Check coverage for selecting WhatsApp variants, multiple Android users, app lock, confirmation for destructive actions, global reply header and footer, accent handling, default recipients and delay, per-rule overrides, configurable repeat prevention, and inbound ignore/unignore commands. WAReply has rule-specific recipients and delay, automatic accent normalization for keyword matching, and fixed loop protection. The remaining defaults and overrides need a behavior comparison.
- [ ] **Backup, import, and statistics.** Verify export and both restore modes, including follow-up relationships. Verify counts and CSV export. Tests cover WAReply’s file formats. Reference-app rule CSV import needs a representative export. Compare contact-level statistics and per-rule message output separately from WAReply’s existing rule statistics and log webhook.
- [ ] **Wear OS and limits.** Watch control is missing. Compare rule count, reply count, multiline limits, and delivery guardrails explicitly. WAReply currently allows 50 rules and five replies per rule and applies cooldowns to prevent loops. The reference advertises unlimited rules.

## 3. Verify the editor

- [ ] Create a basic local rule with online options collapsed. Add and remove replies, insert a placeholder, choose send mode, and save.
- [ ] Reopen a configured online rule. Check that its fields are visible and keep their draft values when collapsed and reopened. Verify a silent rule hides the reply controls and the offline flavors omit online options.
- [ ] Repeat in light and dark themes, Hebrew and Arabic, and with large font and the keyboard open. Check that labels wrap and Save remains reachable.

Run the isolated phone suite and JVM tests using [the development guide](../DEVELOPMENT.md). Record live comparison results separately from tests that exercise WAReply alone.

## WAReply verification for this pass

- [x] 144 JVM tests passed in each of the GitHub, F-Droid, and Play debug flavors. GitHub debug lint and APK assembly passed.
- [x] All 68 matching, timing, advanced-rule, and schedule checks passed on the isolated phone build across separate runs. A fixed-delay case missed its deadline on the first combined run and passed in the timing rerun.
- [x] On one Android phone in dark mode, the editor showed reply composition actions and opened and closed the optional online fields in English, Hebrew, and Arabic.
- [x] The phone suite observed Android deliver 1,024 characters from both longer synthetic notifications. The JVM suite covers WAReply’s own 2,048-character limit.
- [ ] Run the same scenarios in AutoResponder for WA. The installed reference app opened a Google Play screen before its rule editor, so this pass used public documentation for the reference behavior.
