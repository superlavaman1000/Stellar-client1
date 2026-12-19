# Stellar Social server

Friends, parties, direct messages, presence and cosmetics sync for Stellar Client, over one WebSocket per client.

```bash
cd server
npm install
npm start          # production: players are verified with Mojang's session server
npm run dev        # local testing: the Mojang check is skipped (never expose this)
npm test
```

Environment variables:

| Variable | What it does |
|---|---|
| `PORT` | Port to listen on (default 8787) |
| `STELLAR_SOCIAL_DEV=1` | Same as `--dev` |
| `STELLAR_FOUNDERS` | Comma-separated UUIDs allowed to wear the Founder's Crown |
| `STELLAR_TESTER_CAPE` | The testing period. On by default: every account that signs in gets the Stellar Tester cape, for good. Set it to `off` at public launch; testers keep theirs |

Earned capes are never sold; the server alone decides who has them (`AWARDS` in `src/stardust.js`):

- **First 100**: the first 100 accounts that ever signed in. Every account gets a join number the first time it signs in (`joined` in the data file, next to the running `joinCount`), numbers are never reused, and accounts from before join numbers are numbered in the order they appear in the file, which is the order they first signed in.
- **Stellar Tester**: written to the account (`awards`) when it signs in while `STELLAR_TESTER_CAPE` is on.

Data is kept in `server/data/users.json`. `GET /health` returns `{ok, online, dev}`.

Put it behind a TLS proxy (wss://) and point the client at it with `-Dstellar.social.url=wss://…` or `STELLAR_SOCIAL_URL`, or set `SocialClient.DEFAULT_URL` before a release.

## Hosting from a PC

Double-click `server/Start Stellar Social.cmd` (or run `node host.js`). It starts the server in normal mode, opens a free Cloudflare tunnel (downloading `cloudflared.exe` to `%LOCALAPPDATA%\StellarSocial` the first time) and publishes the tunnel's `wss://` address to `data/social.json` on GitHub, from its own clone in `%LOCALAPPDATA%\StellarSocial\publish`. The mod and launcher read that file, and look again after a few failed connections, so they follow the address when it changes. Social is online while the window is open.

## Signing in

Like a Minecraft server: the client sends `hello` with its name, the server answers with a random `serverId`, the client calls Mojang's session `join` with its access token and that id, then sends `auth`. The server asks Mojang `hasJoined` and only then trusts the account. Access tokens never reach Stellar.

## Try it locally

`node server/dev/bots.js` starts a dev server on port 8790 with bot players: Orion accepts friend requests, messages you and invites you to a party, Nova_PvP sends you a friend request, and Comet is an offline friend. Start the game with `-Dstellar.social.url=ws://127.0.0.1:8790`.

## Protocol

Every message is JSON with a `t` field.

Client → server: `hello`, `auth`, `presence {server, status}`, `friend_add {name}`, `friend_accept|friend_decline|friend_cancel|friend_remove {uuid}`, `dm {to, text}`, `party_create`, `party_invite {uuid}`, `party_accept|party_decline {id}`, `party_leave`, `party_kick|party_promote {uuid}`, `party_chat {text}`, `party_warp {server}`, `cosmetics_set {equipped}`, `cosmetics_get {uuids}`.

Server → client: `challenge`, `welcome`, `state` (friends, requests, party, invites), `notify {kind, who}`, `dm`, `party_chat`, `cosmetics {players}`, `ok`, `error`.
