# Stellar Client privacy notice

Last updated: 17 December 2026

This notice explains what the Stellar Launcher and the Stellar mod send, store and share. Stellar has no ads, no analytics and no tracking.

## Your Microsoft account

When you sign in, the launcher talks to Microsoft, Xbox Live and Mojang only, the same way Minecraft's own launcher does. Stellar never sees your password. Your sign-in tokens are saved on your PC in `%APPDATA%\Stellar Launcher\accounts.dat`, encrypted with Windows when Windows allows it. Signing out removes them.

## Stellar Social

Stellar Social powers friends, parties, messages, joining friends' servers, Stellar Sync, the Workshop, Stardust and cosmetics. It is run by the Stellar Client team. You can switch it off in the launcher's Settings; with it off, none of the data below is sent.

To prove who you are, Stellar Social asks Mojang's session server to confirm your sign-in, like a Minecraft server does. It never receives your password or sign-in token.

**What Stellar Social stores:**

- Your Minecraft name and UUID, and when you were last online.
- Your friends, friend requests, favourites and blocked players.
- Your Stardust balance, the cosmetics you own and the ones you wear. Other Stellar players can see the cosmetics you wear.
- Stellar Sync backups, only when you make one. A backup holds your Stellar settings and profiles, waypoints (with their coordinates and server names), wardrobe and statistics. Only you can download it.
- Items you publish to the Workshop, which everyone can see with your name.
- Reports you send about other players: who you reported, why, and when.

**What it passes on without storing:**

- Your online status and the server you're playing on go to your friends. You can appear offline or turn off sharing your server.
- Direct messages and party chat are delivered to the people they're for. They are not saved on the server.
- To show cosmetics, the mod asks Stellar Social about the players near you, by UUID.

Stellar Social doesn't log IP addresses. The network provider in front of it can see your IP address, as with any online service.

## Other connections

- **Game files:** Minecraft, Java and libraries are downloaded from Mojang, Fabric from FabricMC, and the Stellar mod from this project's GitHub releases.
- **Modrinth:** Browse, mod updates and the performance mods use Modrinth's public API.
- **GitHub:** news, badges, server rules, PvP Styles and public configs are downloaded from this repository.
- **Tier Tagger** (off unless you switch it on): looks up the players you see on mctiers.net to show their PvP tiers.
- **Share link for crash logs:** only when you press it. After asking you, the launcher uploads the game output to mclo.gs, with sign-in tokens and your Windows user name removed.
- **Discord status** (only while Discord is running and the setting is on): your status goes to the Discord app on your PC.

Each of these services has its own privacy policy.

## Deleting your data

Everything Stellar keeps on your PC is in `%APPDATA%\Stellar Launcher` and your Minecraft `config` folder; delete them to remove it. To have your Stellar Social data deleted, [open an issue](https://github.com/superlavaman1000/Stellar-client1/issues) titled "Delete my Stellar Social data" with just your Minecraft name. Don't post anything private there.

## Changes

If this notice changes, the new version will be here with a new date.

Not an official Minecraft product. Not approved by or associated with Mojang or Microsoft.
