# Releasing boxable

Releases go to Artifactory: `https://maven.zoomdata.com/artifactory/ext/com/logi/composer/boxable/`.
Each version is published once and never overwritten.

## One-time setup (repo admin)

In GitHub, go to **Settings → Environments → New environment** and name it `artifactory-release`:

- **Required reviewers**: the people allowed to approve a release.
- **Deployment branches and tags**: limit to tags (for example `*.*.*`).
- **Environment secrets**: `ARTIFACTORY_USER` and `ARTIFACTORY_TOKEN`, from a deploy-only account that can write to `ext`.

## Release with CI (preferred)

1. Make sure master is green and holds what you want to release.
2. Set the release version, then commit, tag and push:
   ```bash
   mvn versions:set -DnewVersion=1.9.0 -DgenerateBackupPoms=false
   git commit -am "Release 1.9.0"
   git tag 1.9.0
   git push origin master 1.9.0
   ```
3. Publish a GitHub Release for tag `1.9.0`. To run it by hand instead, start **Actions → Artifactory Release → Run workflow** with that tag.
4. The `build` job runs these checks, then builds and runs the tests:
   - the tag is on master
   - the tag matches the pom version
   - the version is not a SNAPSHOT
   - the version is not in Artifactory yet

   The job summary lists the SHA-256 of each jar.
5. A reviewer approves the `publish` job. It uploads the exact files that were built (jar, sources jar and pom), then downloads them again and compares them byte for byte.
6. Bump master to the next snapshot:
   ```bash
   mvn versions:set -DnewVersion=1.9.1-SNAPSHOT -DgenerateBackupPoms=false
   git commit -am "Prepare 1.9.1-SNAPSHOT"
   git push origin master
   ```

## Release from a machine (fallback)

Do steps 1 and 2 above. Then, on `master` at the tagged commit, run:

```bash
scripts/release.sh --dry-run   # checks + build only
scripts/release.sh             # asks you to type the version, then publishes
```

`~/.m2/settings.xml` needs a `<server>` with id `zoomdata-artifactory-libs`. To use a different one, set `ARTIFACTORY_SERVER_ID`.
