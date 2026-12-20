# Private source, public releases

Stellar's source code lives in the private repo **superlavaman1000/Stellar-client-source**.
Everything players need stays in the public repo **superlavaman1000/Stellar-client1**:

- the website (GitHub Pages, https://stellar-client.com),
- GitHub Releases, which the launcher's auto-updater and Stellar mod download read,
- the files launchers and the mod read from `raw.githubusercontent.com` (`data/`, `styles.json`, `public.json`, `icon.png`),
- issues, `LICENSE`, `PRIVACY.md` and `THIRD_PARTY_NOTICES.md`.

Don't commit to the public repo by hand. `.github/workflows/publish-public.yml` copies the files listed in
`tools/sync-public.sh` there on every push to `main`, and `release.yml` publishes each tag's release there.
To make another file public, add it to `PUBLIC_PATHS` in `tools/sync-public.sh` and to the workflow's `paths`.

## The PUBLIC_REPO_TOKEN secret

Both workflows need a token that can write to the public repo:

1. GitHub → Settings → Developer settings → Personal access tokens → **Fine-grained tokens** → Generate new token.
2. Resource owner: superlavaman1000. Repository access: **Only select repositories** → `Stellar-client1`.
3. Repository permissions: **Contents: Read and write**, **Workflows: Read and write**.
4. Copy the token, then in **this** repo: Settings → Secrets and variables → Actions → New repository secret,
   name `PUBLIC_REPO_TOKEN`.

When the token expires, releases fail with "Add the PUBLIC_REPO_TOKEN secret": make a new one the same way.

## Cloning

    git clone https://github.com/superlavaman1000/Stellar-client-source.git

An older clone still pointing at `Stellar-client1` must switch:

    git remote set-url origin https://github.com/superlavaman1000/Stellar-client-source.git
