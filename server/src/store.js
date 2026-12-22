'use strict';
// Users, friends, saved cosmetics, Stellar Sync backups and Workshop items, kept in one JSON file. Writes are batched.
const fs = require('fs');
const path = require('path');

class Store {
  constructor(file) {
    this.file = file;
    this.users = {};
    /** Workshop item id -> item (with its data). */
    this.workshop = {};
    this.reports = [];
    /**
     * Discord linking: `links` maps a Discord user id to the Minecraft account it linked, for good (one each
     * way); `invite` is the community invite the Discord bot reported.
     */
    this.discord = { links: {}, invite: '' };
    /**
     * The highest join number ever given out. Each account gets the next one the first time it signs in and
     * keeps it for good; numbers are never reused, even if an account is removed.
     */
    this.joinCount = 0;
    this.byName = new Map();
    this.timer = null;
    if (file && fs.existsSync(file)) {
      try {
        const saved = JSON.parse(fs.readFileSync(file, 'utf8'));
        this.users = saved.users || {};
        this.workshop = saved.workshop || {};
        this.reports = saved.reports || [];
        if (saved.discord && typeof saved.discord === 'object') {
          this.discord = { links: saved.discord.links || {}, invite: typeof saved.discord.invite === 'string' ? saved.discord.invite : '' };
        }
        this.joinCount = Number.isInteger(saved.joinCount) && saved.joinCount > 0 ? saved.joinCount : 0;
      } catch (e) {
        // Never save over it: the next write would replace everyone's friends with an empty list.
        const aside = `${file}.damaged-${Date.now()}`;
        fs.renameSync(file, aside);
        console.error(`Could not read ${file} (${e.message}). It was kept as ${aside}; starting empty.`);
      }
    }
    for (const [uuid, u] of Object.entries(this.users)) this.byName.set(u.name.toLowerCase(), uuid);
    this.numberAccounts();
  }

  /**
   * Join numbers for accounts from before they existed. The file lists users in the order they first signed
   * in (a user is added once, at the end, and never moved), so that order is their join order. Accounts that
   * already have a number keep it.
   */
  numberAccounts() {
    const valid = (u) => Number.isInteger(u.joined) && u.joined >= 1;
    const taken = new Set();
    let missing = false;
    for (const u of Object.values(this.users)) {
      // a number can belong to one account only: a repeat (a hand-edited file) is numbered again
      if (valid(u) && !taken.has(u.joined)) taken.add(u.joined);
      else {
        delete u.joined;
        missing = true;
      }
    }
    for (const n of taken) this.joinCount = Math.max(this.joinCount, n);
    if (!missing) return;
    for (const u of Object.values(this.users)) if (!valid(u)) u.joined = ++this.joinCount;
    this.save();
  }

  /** Creates or refreshes a user when they sign in (names can change). */
  touch(uuid, name) {
    let u = this.users[uuid];
    if (!u) {
      u = this.users[uuid] = { name, friends: [], incoming: [], outgoing: [], cosmetics: {}, lastSeen: 0, joined: ++this.joinCount, joinedAt: Date.now() };
    }
    u.favorites = u.favorites || [];
    u.blocked = u.blocked || [];
    if (u.name !== name) {
      if (this.byName.get(u.name.toLowerCase()) === uuid) this.byName.delete(u.name.toLowerCase());
      u.name = name;
    }
    this.byName.set(name.toLowerCase(), uuid);
    u.lastSeen = Date.now();
    this.save();
    return u;
  }

  get(uuid) {
    // own keys only: "__proto__" is not a player
    return Object.hasOwn(this.users, uuid) ? this.users[uuid] : null;
  }

  /** A Workshop item, or null. */
  item(id) {
    const key = typeof id === 'string' ? id : '';
    return Object.hasOwn(this.workshop, key) ? this.workshop[key] : null;
  }

  findByName(name) {
    return this.byName.get(String(name).toLowerCase()) || null;
  }

  save() {
    if (!this.file || this.timer) return;
    this.timer = setTimeout(() => {
      try {
        this.flush();
      } catch (e) {
        // The disk is full, or a virus scanner holds the file: keep running and try again shortly.
        console.error('Could not save, trying again', e.message);
        this.timer = setTimeout(() => {
          this.timer = null;
          this.save();
        }, 5000);
      }
    }, 500);
  }

  flush() {
    clearTimeout(this.timer);
    this.timer = null;
    if (!this.file) return;
    fs.mkdirSync(path.dirname(this.file), { recursive: true });
    const tmp = this.file + '.tmp';
    fs.writeFileSync(tmp, JSON.stringify({ users: this.users, workshop: this.workshop, reports: this.reports, joinCount: this.joinCount, discord: this.discord }));
    fs.renameSync(tmp, this.file);
  }
}

module.exports = { Store };
