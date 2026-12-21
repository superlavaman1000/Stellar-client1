#!/usr/bin/env node
'use strict';
// Builds the weapon and tool skins (designs in skins.js) into the mod's resources:
//   textures/item/skins/<id>.png (+ .mcmeta when it moves)   the skin's texture, in the item atlas
//   models/item/skins/<id>.json                               the 3D model, or a handheld sprite model
//   items/skins/<id>/<tier>.json (items/skins/<id>.json)      one item model per tier, tinting the gem
//   textures/cosmetics/item_skins/<id>.png                    the shop and wardrobe picture (256 x 256)
// The game picks the item model (com.stellarclient.cosmetics.items.ItemSkins). Run from the repo root after
// changing a skin: node tools/itemskins/build.js   (--preview writes a contact sheet to the given file)
const fs = require('fs');
const path = require('path');
const E = require('./engine');
const png = require('./png');
const { models, sprites } = require('./skins');

const root = path.join(__dirname, '..', '..');
const assets = path.join(root, 'src/main/resources/assets/stellar');

/** Tier colours for the gem (the item's material). Order matters only for the preview. */
const TIERS = {
  wooden: '#a77b48', stone: '#9b9b9b', copper: '#e07b4c', iron: '#eeeeee', golden: '#ffd23f', diamond: '#4fe8dc', netherite: '#6a5670',
};

/** Every skin: its Cosmetic id (lower case), the item it is for, and how it is made. */
const SKINS = [
  { id: 'starforged_sword', kind: 'sword', model: models.starforged },
  { id: 'emberfang_sword', kind: 'sword', model: models.emberfang, icon: { tint: 'netherite' } },
  { id: 'frostbite_sword', kind: 'sword', sprite: 'frostbite' },
  { id: 'blossom_sword', kind: 'sword', sprite: 'blossom', icon: { tint: 'golden' } },
  { id: 'runecleaver_axe', kind: 'axe', model: models.runecleaver },
  { id: 'frontier_axe', kind: 'axe', sprite: 'frontier', icon: { tint: 'iron' } },
  { id: 'geode_pickaxe', kind: 'pickaxe', model: models.geodeBreaker, icon: { tint: 'netherite' } },
  { id: 'prospector_pickaxe', kind: 'pickaxe', sprite: 'prospector', icon: { tint: 'golden' } },
  { id: 'thunderhead_mace', kind: 'mace', model: models.thunderhead },
];

function write(file, data) {
  fs.mkdirSync(path.dirname(file), { recursive: true });
  fs.writeFileSync(file, data);
}
const json = (o) => JSON.stringify(o, null, 2) + '\n';
const signed = (c) => c | 0;

const pictures = [];
for (const skin of SKINS) {
  const tex = 'stellar:item/skins/' + skin.id;
  const tintName = (skin.icon && skin.icon.tint) || 'diamond';
  let picture;
  if (skin.model) {
    const model = skin.model();
    const baked = E.bake(model);
    write(path.join(assets, 'textures/item/skins', skin.id + '.png'), png.encode(baked.size, baked.size * baked.frames, baked.px));
    const meta = E.mcmeta(model);
    const metaFile = path.join(assets, 'textures/item/skins', skin.id + '.png.mcmeta');
    if (meta) write(metaFile, json(meta));
    else if (fs.existsSync(metaFile)) fs.unlinkSync(metaFile);
    write(path.join(assets, 'models/item/skins', skin.id + '.json'), json(E.modelJson(model, baked, tex)));
    picture = E.renderModel(model, baked, 256, { tint: skin.kind === 'mace' ? 0xffffffff : E.hex(TIERS[tintName]), ...(skin.icon || {}) });
  } else {
    const s = sprites[skin.sprite]();
    // layer0: the art (several frames stacked when it moves), layer1: the grey gem, tinted by tier
    const frames = s.frames;
    const art = [];
    for (const f of frames) art.push(...f.px);
    write(path.join(assets, 'textures/item/skins', skin.id + '.png'), png.encode(16, 16 * frames.length, art));
    const metaFile = path.join(assets, 'textures/item/skins', skin.id + '.png.mcmeta');
    if (frames.length > 1) write(metaFile, json({ animation: { frametime: s.frametime || 2, interpolate: !!s.interpolate } }));
    else if (fs.existsSync(metaFile)) fs.unlinkSync(metaFile);
    write(path.join(assets, 'textures/item/skins', skin.id + '_gem.png'), png.encode(16, 16, s.gem.px.map(E.grey)));
    write(path.join(assets, 'models/item/skins', skin.id + '.json'), json({
      parent: skin.kind === 'mace' ? 'minecraft:item/handheld_mace' : 'minecraft:item/handheld',
      textures: { layer0: tex, layer1: tex + '_gem' },
    }));
    picture = E.renderSprite([{ spr: frames[0] }, { spr: { w: 16, h: 16, px: s.gem.px.map(E.grey) }, tint: E.hex(TIERS[tintName]) }], 256);
  }
  // the item models: one per tier, white art and a tier-coloured gem
  const modelRef = 'stellar:item/skins/' + skin.id;
  const itemsDir = path.join(assets, 'items/skins');
  if (skin.kind === 'mace') {
    write(path.join(itemsDir, skin.id + '.json'), json({ model: { type: 'minecraft:model', model: modelRef } }));
  } else {
    for (const [tier, colour] of Object.entries(TIERS)) {
      write(path.join(itemsDir, skin.id, tier + '.json'), json({ model: { type: 'minecraft:model', model: modelRef, tints: [
        { type: 'minecraft:constant', value: -1 }, { type: 'minecraft:constant', value: signed(E.hex(colour)) },
      ] } }));
    }
  }
  picture = E.dropShadow(picture, 256, 4, 6, 5, 0.5);
  write(path.join(assets, 'textures/cosmetics/item_skins', skin.id + '.png'), png.encode(256, 256, picture));
  pictures.push(picture);
  console.log('Built ' + skin.id);
}

const pv = process.argv.indexOf('--preview');
if (pv > 0) {
  // a contact sheet of the pictures on a dark card colour
  const cols = 5, rows = Math.ceil(pictures.length / cols), S = 256;
  const sheet = new Array(cols * S * rows * S).fill(0xff1a1d24);
  pictures.forEach((p, i) => {
    const ox = (i % cols) * S, oy = Math.floor(i / cols) * S;
    for (let y = 0; y < S; y++) for (let x = 0; x < S; x++) {
      const c = p[y * S + x], a = E.A(c) / 255;
      const j = (oy + y) * cols * S + ox + x;
      sheet[j] = E.mix(sheet[j], c | 0xff000000, a);
    }
  });
  write(process.argv[pv + 1], png.encode(cols * S, rows * S, sheet));
}

module.exports = { SKINS, TIERS };
