# Custom server example

A small server for trying the **Web server** reply type. It uses only the Python 3 standard library. Read [the format guide](../../docs/custom-server.md) first.

## Run it

```
python3 server.py
```

It listens on `http://127.0.0.1:8080`. Change the port with `PORT=9000`. To require a token, start it with `TOKEN=mysecret python3 server.py`, then add the header `Authorization: Bearer mysecret` to the rule.

The `answer` function in `server.py` is the place for your own logic. It returns a list of replies. An empty list answers `204`, which makes WAReply use the rule's own written reply.

## Try it without a phone

```
curl -i -X POST http://127.0.0.1:8080 \
  -H 'Content-Type: application/json' \
  -d '{"message":"What are your opening hours?","sender":"Dana","group":"","isGroup":false,"number":"","rule":"Hours","time":1765000000000}'
```

You should see `200` and `{"replies": ["Hi Dana, we are open 9 to 6, Sunday to Thursday."]}`.

## Reach it from a phone

WAReply only talks to `https://` addresses and does not accept a self-signed certificate, so `http://192.168.x.x:8080` will not work. Pick one:

- **A tunnel.** Run `cloudflared tunnel --url http://127.0.0.1:8080` or `ngrok http 8080`. Each prints an `https://` address. Paste it into the rule's web address. Anyone who knows that address can call your server, so start the server with a `TOKEN` and add the matching header in the rule. Quick tunnel addresses change when you restart the tunnel.
- **Your own domain with a real certificate.** Put a reverse proxy such as Caddy in front of the server. It gets a trusted certificate by itself.

Then open the rule, choose **Web server**, paste the address, add the header if you use a token, and press **Test**.

## What is checked and what is not

The app's request and reply handling is tested against a real local server in `CustomServerFlowTest`. This example server was run and called with `curl` using the same request shape. The tunnel steps and a phone connecting through them were not tried on a device.
