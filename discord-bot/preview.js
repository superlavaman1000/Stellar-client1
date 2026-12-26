const fs = require('node:fs')
const { forms, sections, channels } = require('./layout')
const { panels } = require('./guide')
const { question } = require('./tickets')
const panel = panels({ state: { channels: {} } })['open-ticket'].embeds[0]
const data = {
  forms,
  panel,
  sections,
  channels,
  choices: forms.map(
    (f) =>
      question({ topic: f[1], closed: false }).components[0].toJSON()
        .components[0].options,
  ),
}
fs.writeFileSync(
  'Ticket preview.html',
  fs
    .readFileSync('preview.template', 'utf8')
    .replace('/*DATA*/', () => JSON.stringify(data)),
)
