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
    this.byName = new Map();
    this.timer = null;
    if (file && fs.existsSync(file)) {
      try {
        const saved = JSON.parse(fs.readFileSync(file, 'utf8'));
        this.users = saved.users || {};
        this.workshop = saved.workshop || {};
        this.reports = saved.reports || [];
      } catch (e) {
        console.error('Could not read', file, e.message);
      }
    }
    for (const [uuid, u] of Object.entries(this.users)) this.byName.set(u.name.toLowerCase(), uuid);
  }

  /** Creates or refreshes a user when they sign in (names can change). */
  touch(uuid, name) {
    let u = this.users[uuid];
    if (!u) {
      u = this.users[uuid] = { name, friends: [], incoming: [], outgoing: [], cosmetics: {}, lastSeen: 0 };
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
    return this.users[uuid] || null;
  }

  findByName(name) {
    return this.byName.get(String(name).toLowerCase()) || null;
  }

  save() {
    if (!this.file || this.timer) return;
    this.timer = setTimeout(() => this.flush(), 500);
  }

  flush() {
    clearTimeout(this.timer);
    this.timer = null;
    if (!this.file) return;
    fs.mkdirSync(path.dirname(this.file), { recursive: true });
    const tmp = this.file + '.tmp';
    fs.writeFileSync(tmp, JSON.stringify({ users: this.users, workshop: this.workshop, reports: this.reports }));
    fs.renameSync(tmp, this.file);
  }
}

module.exports = { Store };
