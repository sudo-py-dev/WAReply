#!/usr/bin/env python3
"""Run end-to-end reply checks on an isolated WAReply debug install."""

import argparse
import json
import re
import shlex
import subprocess
import time
import uuid
import xml.etree.ElementTree as ET

PACKAGE = "com.wareply.app.fakechat"
ACTIVITY = PACKAGE + "/com.wareply.app.MainActivity"
LISTENER = PACKAGE + "/com.wareply.app.service.ReplyListener"
RECEIVER = PACKAGE + "/com.wareply.app.debug.FakeChatReceiver"
RUN = "qa" + uuid.uuid4().hex[:8]
listener_pid = None


def adb(*args, data=None):
    return subprocess.run(
        ["adb", *args], input=data, capture_output=True, text=True, check=True, timeout=25
    ).stdout


def shell(*args, data=None):
    return adb("shell", shlex.join(args), data=data)


def rule(name, trigger=None, replies=None, **options):
    return dict(id=RUN + name, trigger=trigger or name, replies=replies or [RUN + name], **options)


def install_rules(rules, enabled=True):
    global listener_pid
    shell("am", "force-stop", PACKAGE)
    root = ET.Element("map")
    ET.SubElement(root, "string", name="rules_v2").text = json.dumps(rules)
    ET.SubElement(root, "boolean", name="enabled", value=str(enabled).lower())
    shell("run-as", PACKAGE, "sh", "-c",
          "mkdir -p shared_prefs && cat > shared_prefs/reply_rule.xml.tmp && "
          "mv shared_prefs/reply_rule.xml.tmp shared_prefs/reply_rule.xml",
          data=ET.tostring(root, encoding="unicode"))
    shell("am", "start", "-W", "-n", ACTIVITY)
    deadline = time.monotonic() + 15
    while True:
        listener_pid = shell("pidof", "-s", PACKAGE).strip()
        if "listener connected" in fake_chat_log():
            break
        if time.monotonic() >= deadline:
            raise AssertionError("The isolated notification listener did not connect")
        time.sleep(0.35)
    shell("input", "keyevent", "KEYCODE_HOME")


def fake_chat_log():
    return adb("logcat", "-d", f"--pid={listener_pid}", "-s", "WAReplyFakeChat:I")


def replies(chat):
    prefix = f"reply in {chat}: "
    return [line.split(prefix, 1)[1] for line in fake_chat_log().splitlines() if prefix in line]


def send(name, body, *, group=None, number=None, sender=None):
    sender = sender or RUN + name
    args = ["am", "broadcast", "-a", "com.wareply.app.debug.FAKE_MESSAGE", "-n", RECEIVER,
            "--es", "sender", sender, "--es", "text", body]
    if group:
        args += ["--es", "group", group]
    if number:
        args += ["--es", "number", number]
    chat = f"g:{group}" if group else f"d:{number or sender}"
    seen = len(replies(chat))
    started = time.monotonic()
    shell(*args)
    return chat, seen, started


def expect(label, notice, expected=(), *, one_of=(), minimum=0, maximum=6):
    chat, seen, started = notice
    target = 1 if callable(expected) or one_of else len(expected)
    deadline = started + (maximum if expected or one_of else 2.0)
    while True:
        actual = replies(chat)[seen:]
        if expected or one_of:
            if len(actual) >= target:
                break
        elif actual:
            break
        if time.monotonic() >= deadline:
            break
        time.sleep(0.18)
    if one_of:
        assert len(actual) == 1 and actual[0] in one_of, (label, actual)
        time.sleep(1.7)  # Longer than the normal gap between two replies.
        assert len(replies(chat)[seen:]) == 1, (label, "sent more than one reply")
    elif callable(expected):
        assert actual and expected(actual[0]), (label, actual)
    else:
        lengths = [line.split("length for ", 1)[1] for line in fake_chat_log().splitlines()
                   if f"length for {chat}: " in line]
        assert actual == list(expected), (label, actual, expected, lengths)
    assert time.monotonic() - started >= minimum, (label, "replied too early")
    print("PASS", label, flush=True)


def matching():
    group = RUN + "Team"
    blocked = RUN + "Blocked"
    phone = "+12025550101"
    today = int(shell("date", "+%u").strip())
    yesterday = (today - 2) % 7 + 1
    install_rules([
        rule("exact", "hello", matchType="EXACT"),
        rule("contains", "needle"),
        rule("prefix", "start", matchType="STARTS_WITH"),
        rule("regex", "^ID[0-9]+$", matchType="REGEX"),
        rule("keywords", "apple,banana"),
        rule("direct", "private"),
        rule("group", "team", chats="GROUPS", only=[group]),
        rule("both", "both", chats="ALL"),
        rule("saved", "saved", contacts="SAVED"),
        rule("unknown", "unknown", contacts="UNKNOWN"),
        rule("only", "phone", only=[phone]),
        rule("ignore", "ignore", ignore=[blocked]),
        rule("today", "today", schedule=dict(days=[today], start=0, end=0)),
        rule("otherday", "otherday", schedule=dict(days=[yesterday], start=0, end=0)),
        rule("disabled", "disabled", enabled=False),
        rule("any", kind="ANY", only=[RUN + "Any"]),
        rule("order1", "ordering"),
        rule("order2", "ordering"),
    ])
    for label, message, result in [
        ("exact match", "HELLO", "exact"), ("exact rejects extra words", "hello there", None),
        ("contains match", "a needle anywhere", "contains"), ("prefix match", "start here", "prefix"),
        ("prefix rejects mid-message", "please start", None), ("regex match", "ID42", "regex"),
        ("regex rejects invalid text", "IDabc", None), ("comma-separated keywords", "banana", "keywords"),
        ("direct messages", "private", "direct"), ("saved contact", "saved", "saved"),
        ("saved contact rejected by unknown filter", "unknown", None),
        ("ignore list allows other contacts", "ignore", "ignore"),
        ("active day schedule", "today", "today"), ("inactive day schedule", "otherday", None),
        ("disabled rule", "disabled", None), ("rule order", "ordering", "order1"),
    ]:
        expect(label, send(str(uuid.uuid4())[:8], message), [RUN + result] if result else ())
    expect("direct rule rejects groups", send("wronggroup", "private", group=group))
    expect("group rule matches group title", send("inteam", "team", group=group), [RUN + "group"])
    expect("group rule rejects direct messages", send("notgroup", "team"))
    expect("both scope answers a group", send("bothgroup", "both", group=RUN + "Both"), [RUN + "both"])
    expect("both scope answers a direct chat", send("bothdirect", "both"), [RUN + "both"])
    expect("unknown number", send("number", "unknown", sender="+12025550102"), [RUN + "unknown"])
    expect("only list matches number URI", send("phone", "phone", number=phone), [RUN + "only"])
    expect("only list rejects other numbers", send("wrongphone", "phone", number="+12025550103"))
    expect("ignore list overrides a match", send("ignored", "ignore", sender=blocked))
    expect("any-message trigger", send("Any", "arbitrary text"), [RUN + "any"])


def timing():
    welcome = RUN + "Welcome"
    quiet = RUN + "Quiet"
    menu = RUN + "Menu"
    expired_menu = RUN + "Expired"
    install_rules([
        rule("welcome", kind="FIRST_MESSAGE", only=[welcome]),
        rule("quiet", "quiet", pauseMinutes=2, only=[quiet]),
        rule("cooldown", "cooldown"),
        rule("multi", "multiple", [RUN + "one", RUN + "two", RUN + "three"]),
        rule("random", "pick", [RUN + "left", RUN + "right"], replyMode="RANDOM"),
        rule("delay", "fixedwait", delayMin=2, delayMax=2),
        rule("range", "rangewait", delayMin=2, delayMax=3),
        rule("menu", "menu", only=[menu, expired_menu]),
        rule("child", "choice", parentId=RUN + "menu", followUpMinutes=1),
        rule("fallback", "choice"),
        rule("placeholders", "template", ["{name}|{first_name}|{group}|{message}|{time}|{date}|{day}"], chats="ALL"),
    ])
    expect("follow-up requires parent", send("otherchat", "choice"), [RUN + "fallback"])
    expect("parent answers in the expiry test chat", send("Expired", "menu"), [RUN + "menu"])
    expiry_start = time.monotonic()
    expect("parent rule answers", send("Menu", "menu"), [RUN + "menu"])
    menu_time = time.monotonic()
    expect("welcome reply", send("Welcome", "hello"), [RUN + "welcome"])
    welcome_time = time.monotonic()
    expect("paused rule answers initially", send("Quiet", "quiet"), [RUN + "quiet"])
    expect("multiple replies in order", send("multi", "multiple"), [RUN + "one", RUN + "two", RUN + "three"])
    time.sleep(max(0, 5.25 - (time.monotonic() - menu_time)))
    expect("active follow-up takes priority", send("Menu", "choice"), [RUN + "child"])
    time.sleep(max(0, 5.25 - (time.monotonic() - welcome_time)))
    expect("welcome reply happens once", send("Welcome", "hello again"))
    expect("pause blocks a later matching message", send("Quiet", "quiet"))
    expect("cooldown rule answers initially", send("cooldown", "cooldown"), [RUN + "cooldown"])
    expect("chat cooldown blocks immediate repeat", send("cooldown", "cooldown"))
    expect("random mode sends exactly one", send("random", "pick"), one_of=[RUN + "left", RUN + "right"])
    expect("fixed delay", send("delay", "fixedwait"), [RUN + "delay"], minimum=1.85, maximum=5)
    expect("random delay range", send("range", "rangewait"), [RUN + "range"], minimum=1.85, maximum=5)
    group = RUN + "Templates"
    expect("reply placeholders", send("template", "template", group=group, sender="Test Sender"),
           lambda text: text.startswith(f"Test Sender|Test|{group}|template|")
           and len(text.split("|")) == 7 and all(text.split("|")))
    expect("menu can reopen", send("Menu", "menu"), [RUN + "menu"])
    time.sleep(max(0, 61 - (time.monotonic() - expiry_start)))
    expect("expired follow-up falls back to a top-level rule", send("Expired", "choice"), [RUN + "fallback"])
    install_rules([rule("off", "off")], enabled=False)
    expect("global automation off", send("off", "off"))


def set_app_pref(name, value):
    """Writes one boolean into the isolated build's app preferences while it is stopped."""
    shell("am", "force-stop", PACKAGE)
    root = ET.Element("map")
    ET.SubElement(root, "boolean", name=name, value=str(value).lower())
    shell("run-as", PACKAGE, "sh", "-c",
          "mkdir -p shared_prefs && cat > shared_prefs/app.xml.tmp && mv shared_prefs/app.xml.tmp shared_prefs/app.xml",
          data=ET.tostring(root, encoding="unicode"))


def press_pending_button(action, timeout=8):
    """Checks the newest waiting-reply notification has both buttons, then presses one.

    The notification's live countdown keeps the shade from going idle, so uiautomator can't read
    it. Instead this sends the same intent the button sends, as the app's own user.
    """
    pattern = re.compile(rf"pkg={re.escape(PACKAGE)} user=UserHandle\{{0\}} id=(\d+) .*?channel=pending_replies[^)]*actions=2")
    deadline = time.monotonic() + timeout
    while True:
        ids = [int(found) for found in pattern.findall(shell("dumpsys", "notification", "--noredact"))]
        if ids:
            break
        if time.monotonic() >= deadline:
            raise AssertionError("No waiting-reply notification with Send now and Cancel")
        time.sleep(0.4)
    receiver = PACKAGE + "/com.wareply.app.service.PendingReplies$Receiver"
    shell("run-as", PACKAGE, "am", "broadcast", "--user", "0", "-n", receiver, "-a", action, "--ei", "id", str(max(ids)))


def parity():
    install_rules([
        rule("except", "price", silent=True, replies=[""]),
        rule("ends", "please", matchType="ENDS_WITH"),
        rule("wild", "order*ready", matchType="WILDCARD"),
        rule("similar", "opening hours", matchType="SIMILAR", similarity=75),
        rule("capture", "(?i)code (\\d+)", ["got {capture_1}"], matchType="REGEX"),
        rule("once", "onetime", once=True),
        rule("once-fallback", "onetime"),
        rule("vip", "vip", only=[RUN + "Tim*"]),
        rule("slow", "slow", delayMin=30, delayMax=30),
        rule("fast", "fast", cancelPending=True),
        rule("catchall", kind="ANY", only=[RUN + "Fallback"]),
    ])
    expect("ends-with match", send("ends", "send it please"), [RUN + "ends"])
    expect("ends-with rejects the start", send("ends2", "please send"))
    expect("wildcard match", send("wild", "Order 7 is READY"), [RUN + "wild"])
    expect("wildcard needs the whole message", send("wild2", "order 7 is ready now"))
    expect("similar match allows a typo", send("similar", "openin hours"), [RUN + "similar"])
    expect("similar rejects other text", send("similar2", "closing time"))
    expect("pattern capture in the reply", send("capture", "my CODE 4242 thanks"), ["got 4242"])
    expect("don't-reply rule blocks lower rules", send("Fallback", "what is the price"))
    expect("catch-all still answers other text", send("Fallback", "hello there"), [RUN + "catchall"])
    expect("once-per-chat answers first", send("Once", "onetime"), [RUN + "once"])
    time.sleep(5.3)  # Past the chat cooldown, so only the rule can stop the second reply.
    expect("a spent once-per-chat rule falls through", send("Once", "onetime again"), [RUN + "once-fallback"])
    expect("once-per-chat history stays scoped to its chat", send("Another", "onetime"), [RUN + "once"])
    expect("name wildcard in only list", send("Timothy", "vip"), [RUN + "vip"])
    expect("name wildcard rejects others", send("Dana", "vip"))

    def never(label, notice, unwanted, after):
        time.sleep(max(0, after - (time.monotonic() - notice[2])))
        assert unwanted not in replies(notice[0])[notice[1]:], (label, replies(notice[0])[notice[1]:])
        print("PASS", label, flush=True)

    slow = send("Pending", "slow")
    time.sleep(5.3)
    expect("cancel-pending rule replies", send("Pending", "fast"), [RUN + "fast"])
    never("the cancelled slow reply never comes", slow, RUN + "slow", after=33)

    set_app_pref("pending_notifications", True)
    install_rules([rule("later", "later", delayMin=20, delayMax=20)])
    notice = send("Later", "later")
    time.sleep(1.5)
    press_pending_button("com.wareply.app.action.SEND_NOW")
    expect("send now from the notification", notice, [RUN + "later"], maximum=10)
    notice = send("Later2", "later")
    time.sleep(1.5)
    press_pending_button("com.wareply.app.action.CANCEL_REPLY")
    never("cancel from the notification", notice, RUN + "later", after=23)
    set_app_pref("pending_notifications", False)


def windows():
    day, hour, minute = map(int, shell("date", "+%u %H %M").split())
    now = hour * 60 + minute
    previous = (day - 2) % 7 + 1
    if now < 1435:
        overnight = dict(days=[previous], start=1439, end=now + 4)
        wrong_day = dict(overnight, days=[day])
    else:
        overnight = dict(days=[day], start=now - 4, end=4)
        wrong_day = dict(overnight, days=[previous])
    install_rules([
        rule("window", schedule=dict(start=(now - 3) % 1440, end=(now + 4) % 1440)),
        rule("outside", schedule=dict(start=(now + 10) % 1440, end=(now + 15) % 1440)),
        rule("overnight", schedule=overnight),
        rule("wrongday", schedule=wrong_day),
        rule("length", "boundary"),
    ])
    expect("inside an hours window", send("window", "window"), [RUN + "window"])
    expect("outside an hours window", send("outside", "outside"))
    expect("overnight window matches its start day", send("overnight", "overnight"), [RUN + "overnight"])
    expect("overnight window rejects the wrong start day", send("wrongday", "wrongday"))
    for length in (2048, 2049):
        notice = send(f"length{length}", "boundary".ljust(length, "x"))
        chat = notice[0]
        started = time.monotonic()
        received = None
        while time.monotonic() - started < 4:
            log = fake_chat_log()
            lengths = [line.rsplit(": ", 1)[1] for line in log.splitlines()
                       if f"received length for {chat}: " in line]
            if lengths:
                received = int(lengths[-1])
                break
            time.sleep(0.18)
        assert f"posted length for {chat}: {length}" in log
        assert received is not None and 0 < received <= length, (chat, length, received)
        expect(f"sent {length} characters; listener received {received}",
               notice, [RUN + "length"] if received <= 2048 else ())


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    suites = {"matching": matching, "timing": timing, "windows": windows, "parity": parity}
    parser.add_argument("--suite", choices=suites, help="Run one group of checks")
    selection = parser.parse_args().suite
    # The isolated package is the only target this script can configure.
    shell("run-as", PACKAGE, "id")
    try:
        shell("pm", "grant", PACKAGE, "android.permission.POST_NOTIFICATIONS")
        shell("cmd", "notification", "allow_listener", LISTENER)
        for name, run in suites.items():
            if selection in (None, name):
                run()
    finally:
        shell("am", "force-stop", PACKAGE)
        shell("cmd", "notification", "disallow_listener", LISTENER)
    print("Fake-chat phone checks passed.", flush=True)


if __name__ == "__main__":
    main()
