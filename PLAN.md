# WAReply plan

WAReply sends automatic replies to WhatsApp and WhatsApp Business messages. It reads
incoming messages through Android notification access and replies through the
notification's reply action. Everything runs on the device, with no server or account.

## Replying

- Reply automatically to WhatsApp and WhatsApp Business messages.
- Set up each reply rule separately, with its own text and options.
- Reply to every message, for example while busy, or only to messages that match a rule.
- Send a welcome message the first time a chat writes in.
- Send several replies from a single rule.
- Send follow-up messages after the first reply.
- Menu replies: offer numbered options and answer the option the sender picks.

## Who gets a reply

- Direct chats with saved contacts.
- Direct chats with unknown numbers.
- Group chats.
- Ignore chosen contacts and groups, or reply only to chosen ones.

## Dynamic reply text

- Placeholders that are filled in when the reply is sent, such as the current time,
  the date and the sender's name.

## Timing

- A schedule that sets when each rule is active.
- A custom delay before a reply is sent.

## AI and integrations

- AI replies from a chat model such as ChatGPT or Gemini, or from a Dialogflow agent.
- Get replies from a Google Sheet or from a web server.
- Tasker and MacroDroid plugin, so other automations can turn rules on or off and react
  to incoming messages.
- Control WAReply from a Wear OS watch.

## Management

- Back up rules to a file and restore them.
- Statistics on messages received, replies sent and automation activity.
- A rule editor for creating, editing, searching and reordering rules.
- Search that highlights matches.

## Reliability

- A "Doesn't work?" check that inspects the phone's settings, runs a live test and
  explains why a message got no reply.
- Battery setup with steps for each phone brand, so the system doesn't stop WAReply
  in the background.

## Status

- Done: everything above except the items below.
- Dialogflow: covered by the web reply, which can call any address that answers with a reply.
- Reacting to incoming messages from Tasker and MacroDroid: planned as an opt-in broadcast that carries the rule name and result, never message text.
- Wear OS: not started. Tasker for Wear OS can already use the on and off broadcasts.
