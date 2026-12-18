// Microsoft sign-in configuration.
//
// clientId is the "Application (client) ID" of the "Stellar Client" app registration in
// Microsoft Entra (Azure). It is public, not a secret. STELLAR_MSA_CLIENT_ID overrides it for testing
// (developer mode only, see devmode.js).
// The registration must also be approved by Mojang for Minecraft API access before sign-in works.
module.exports = {
  clientId: require('./devmode').devEnv('STELLAR_MSA_CLIENT_ID') || 'e3b097a1-9427-4a5d-bb2f-b955b11058b5',
};
