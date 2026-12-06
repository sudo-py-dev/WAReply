# Custom server replies

A rule can ask your own server for the reply. Set the reply type to **Web server**, enter an https address, and press **Test**. WAReply sends each matching message to your server and sends back what it answers. The rule's written replies stay as the fallback.

This option is in the GitHub build. A small server to try it with is in [examples/custom-server](../examples/custom-server/README.md).

## What your server receives

A `POST` with a JSON body, `Content-Type: application/json; charset=utf-8`:

```json
{
  "message": "Hi, are you open today?",
  "sender": "Dana",
  "group": "",
  "isGroup": false,
  "number": "+972500000000",
  "rule": "Opening hours",
  "time": 1765000000000
}
```

| Field | Meaning |
| --- | --- |
| `message` | The incoming text, up to 2048 characters. |
| `sender` | The sender's name as WhatsApp shows it. Empty when unknown. |
| `group` | The group title for a group chat, otherwise empty. |
| `isGroup` | `true` for a group chat. |
| `number` | The sender's number when WhatsApp shows it, otherwise empty. |
| `rule` | The name of the rule that matched. |
| `time` | When the message arrived, in milliseconds since 1970. |

Nothing else is sent. Unknown fields may be added later, so ignore keys you do not know.

## What your server returns

Answer with status `200` and a JSON object. One reply:

```json
{"reply": "We are open until 6 pm."}
```

Several replies, sent in order (or one at random, as the rule's send mode says):

```json
{"replies": ["We are open until 6 pm.", "See you soon!"]}
```

Each reply may also be written as an object with a `message` or `reply` text. Blank replies are dropped, each reply is cut to 1000 characters, and at most 5 are used.

If the answer is anything else, WAReply sends the rule's own written replies instead. That covers an error status, a redirect, an answer that is not JSON, an empty reply, a timeout and no connection.

## Keeping it safe

- The address must start with `https://`. It cannot contain a user name or password.
- Redirects are never followed. Answer from the address you entered.
- To prove a request came from your phone, add a header in the rule, one `Name: value` per line, such as `Authorization: Bearer your-token`. Up to 10 headers. `Host`, `Content-Type`, `Content-Length`, `Transfer-Encoding`, `Connection` and `Expect` are set by WAReply and cannot be changed.
- On the phone, headers are stored encrypted with a key from the Android Keystore, like the AI key. If the phone's Keystore does not work they are not stored, so set them again after fixing it.
- Headers are never written into a backup file. Importing a backup removes the address and the headers, so a file from someone else cannot send your messages anywhere.
- Limits: 8 seconds to connect, 8 seconds of silence, 15 seconds in total, and an answer of at most 16 KB.
- Your server sees the messages you route to it. Use an address you control, and keep its token private.
