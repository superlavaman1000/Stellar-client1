// Microsoft sign-in configuration.
//
// clientId is the "Application (client) ID" of the Stellar Launcher app registration in
// Microsoft Entra (Azure). It is public, not a secret. Leave it empty to run in offline test mode.
// The registration must also be approved by Mojang for Minecraft API access before sign-in works.
module.exports = {
  clientId: process.env.STELLAR_MSA_CLIENT_ID || '',
};
