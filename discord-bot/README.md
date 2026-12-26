# ✦ Stellar Client Discord

Open **Ticket preview.html** to try all four forms locally. It uses sample staff names and sends nothing. The live bot runs from **Start Stellar.cmd** on Windows with Node.js 24. For another host, use npm ci --ignore-scripts followed by npm start.

## First launch

1. Use an empty Discord server you own. Name it **Stellar Client** and optionally use **Stellar.png** as the icon. The bot builds inside the server. It leaves existing channels, the server name, icon, default permissions and moderation settings alone.
2. Create a dedicated application in the [Discord developer portal](https://discord.com/developers/applications). On the Bot page enable **Server Members Intent** and **Message Content Intent** and save. Copy or reset the bot token privately. Leave the Interactions Endpoint URL empty for gateway delivery.
3. Turn on Developer Mode in Discord under Settings → Advanced. Right-click your server and copy its Server ID.
4. Run **Start Stellar.cmd**. The first launch opens a local .env file. Put the bot token after DISCORD_TOKEN= and the server ID after DISCORD_GUILD_ID=. Save and close Notepad. Keep this file private. Never paste a token into Discord or chat. A bot token is different from the application secret.
5. Optional settings include OPENAI_API_KEY for AI support, STELLAR_DOWNLOAD_URL for an official HTTPS download link, and AI_DAILY_LIMIT (60 requests per UTC day by default). Restart after changes. The local guide works without an API key.
6. Open the invitation URL printed in the terminal and authorize the app. The invitation requests channel and role management without Administrator. Keep its highest role above the roles it assigns. If commands are missing after inviting, restart the bot once.
7. As the server owner, use **/setup** in your existing general channel. Review the counts and click **Build or refresh server**. Allow a few minutes. The bot saves IDs after each creation. Repeat setup to resume or refresh panels. For name collisions, rename unrelated existing roles first. A fresh server is easiest.
8. Assign trusted people Moderator, Support and Developer manually. Test with an ordinary member before sharing the invitation. Check rules acceptance, ticket visibility, closed ticket permissions and boost access. Legacy channels keep their prior access rules.
9. Leave one copy running with a persistent data folder. Closing the terminal, sleep or shutdown pauses the bot and timers. Use a continuously running host for 24/7 service. Keep data/<server-id>.json backed up and private. It maps channel and role IDs, ticket state, restrictions and usage. Never ship it with the bot.

## Running it from more than one PC

Anyone with this folder and the bot's token can run the bot, but only one copy is on at a time.

- **Setup on a new PC:** install Node.js 24, run **Start Stellar.cmd** in this folder and put the bot token and server ID in the .env it opens. Get the token from the bot's owner privately, never in a Discord channel. Optionally add `STELLAR_BOT_NAME=<your name>`, so the other PC sees who has the bot on.
- **One at a time:** the copy that is on keeps a message up to date in **#stellar-bot-sync**, a private channel that only the bot and server admins can see. A copy that starts while another one is on says where it's running and stops.
- **Taking over:** close the bot on the other PC (Ctrl+C or close its window), and yours can start right away. If the other PC crashed, went to sleep or lost its internet, wait 3 minutes.
- **Memory:** the bot's memory (`data/<server-id>.json`: channels, roles, tickets, releases already posted) is attached to that message and kept up to date. A new PC picks it up when it starts, so there's no need to copy files or run /setup again.
- **/link:** linking only works on the PC that also runs the Stellar shop server (`server/`). On other PCs it answers that the servers are offline. Everything else works.
- **Keeping .env and data outside the repo:** set `STELLAR_BOT_HOME` to another folder before starting, and the bot reads its .env and data/ there. This folder's .gitignore already keeps .env, data and logs out of git.

## Community

- **/stellar** gives quick links. Accept the rules for Member access. Use the roles panel for update, beta and event alerts.
- **/boost** refreshes booster access. A current server boost unlocks a lounge, previews and voice. Benefits sync on startup, setup and member updates.
- **/suggest** posts ideas and adds voting reactions. **/slowmode** lets moderators set a community chat cooldown.
- **/publish** lets the owner, moderators and developers publish announcements, updates, events, giveaway notices, status and previews. To enable opted-in role notifications, allow Mention Everyone only for the bot in the relevant announcement channels. Otherwise publishing works silently. The bot does not manage purchases or draw giveaway winners.
- **/ask** answers privately. With AI enabled, the typed question and product guide go to OpenAI, with store set to false. API charges can apply. Chat histories, ticket forms and transcripts are excluded. The local FAQ is used when AI is off, unavailable or capped. Edit guide.js as releases change. Check answers against your build before announcing features.
- **/link code:<code>** links a member's Minecraft account. The code comes from **Link Discord** in the Stellar Launcher and works for 10 minutes. Each Discord account and each Minecraft account can link once, for good, and the first link gives 1000 Stardust and the Discord cape. The reply is private.
  - The bot asks Stellar Social on this PC (`http://127.0.0.1:8787`), using the secret in `Stellar-client1/server/data/link-secret.txt` (Stellar Social makes it the first time it starts).
  - Change these with `STELLAR_SOCIAL_HTTP` and `STELLAR_LINK_SECRET_FILE` in .env.
  - A role named **Linked**, if you make one below the bot's role, is given to linked members. The bot never creates it.
- **Invite**: at startup the bot reuses a permanent invite to the rules channel, or makes one. It prints the invite and hands it to Stellar Social, so the launcher's Join Discord button works.

## Support

- **/ticket** or 🎫┃open-ticket opens General Support, Punishment Appeals, Player Report or Payment Support. The member fills out a form, receives a private channel and selects a reason. Video links are optional. Do not collect payment credentials. Payment Support routes issues to staff.
- The member, Support, Moderator, bot and administrators can see an open ticket. The user receives DM updates when permitted. One open ticket per member. A ticket closes after three hours without a reason or 24 hours waiting for a reply after staff answer. The one-minute sweep runs while connected. A member reply clears the second timer.
- **/tickets** lists open tickets. Claim assigns a staff member and posts a notice. Release returns the case to the queue. Close asks for confirmation. Staff can reopen or use **/case** for claim, close, reopen and export. **/ticketaccess** restricts or restores a member’s ability to open new tickets.
- Closed channels remain in a staff archive until an administrator removes them. A new archive category is created at 50 channels. Discord server limits still apply. Set a retention policy, review old tickets regularly and remove channels when no longer needed. Export returns a private text file containing up to 10,000 recent messages with attachment names only. No transcript is sent to AI.
- **/setup** updates the bot’s own panels. It does not reset existing channel permission edits. Review them before adding moderators. Read-only areas assume ordinary users lack administrative roles.

## Troubleshooting

- Missing Access or Missing Permissions usually means the bot lacks a permission or is below a role it needs to assign. Recheck its invitation and role order.
- Disallowed Intents means the two switches under Bot need attention. Some applications require Discord approval.
- Run **npm test** for offline tests. Run **node preview.js** to rebuild the preview after changing the forms or panel.
- Keep .env, data and node_modules out of shared ZIPs. If a credential is exposed, rotate it immediately.

[Discord permissions](https://docs.discord.com/developers/topics/permissions) · [Gateway intents](https://docs.discord.com/developers/events/gateway#gateway-intents) · [OpenAI Responses API](https://developers.openai.com/api/docs/guides/migrate-to-responses)
