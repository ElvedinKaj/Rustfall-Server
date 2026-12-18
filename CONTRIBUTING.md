# Contributing to Rustfall

## One change per branch

1. Fetch and pull the latest `main`. Create a short branch like `fix/guardian-phase-two` or `feature/trader-menu`. In GitHub Desktop use **Current branch → New branch**.
2. Coordinate ownership of models, audio, textures and large map edits in an issue. Include any matching plugin and asset changes in the same pull request.
3. Review the changed files before committing. Leave out worlds, player records, host settings, logs, third-party plugins, JARs, generated packs and credentials. Never copy an entire live plugin folder into this repository.
4. Build and test. Commit with a description of the gameplay change. Publish the branch and open a pull request targeting `main`. Include reproduction steps, test results and any deployment requirements.
5. Ask a teammate to review. Resolve conflicts and rerun checks before merging. Use a follow-up revert pull request if a merge introduces a regression. Avoid rewriting shared history.

## Releases

- Use a unique version for every deployable release. Update `pom.xml`, `src/main/resources/plugin.yml` and the release notes together. Update the pack description in `resource-pack/pack.mcmeta` when assets change.
- After a full staging test, create an annotated tag on the tested commit, for example `git tag -a v0.7.107 -m "RustfallCore 0.7.107"` and `git push origin v0.7.107`. Never move an existing release tag.
- Attach the tested JAR and permitted pack ZIP to a private GitHub Release. Record the matching plugin, pack, Paper and BetterModel versions, pack SHA-1, migrations and known issues. Keep historical builds out of the Git tree.
- Back up world data, shop/NPC data, server properties and configs separately before deploying. Stop the server, deploy the tested combination and verify a join. For rollback, stop again and restore the previous matched JAR, configuration, pack URL and SHA-1, plus any state affected by migrations.
