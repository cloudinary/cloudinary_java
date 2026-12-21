# Releasing

## Release a new version

1. In GitHub Actions, run **Release PR**. Enter `patch`, `minor`, `major` or an explicit version
   such as `2.7.0`.
2. Open the "Version X" pull request it creates. Edit the new `CHANGELOG.md` entry if needed.
3. Get it approved and merge it.

The merge starts the **Release** workflow, which runs these jobs in order:

| Job | What it does |
|---|---|
| Check version | Reads the version and stops if it is already tagged |
| Test | Runs the test suite against a fresh test cloud |
| Build | Builds the jars and poms of all modules |
| Sign | Signs them and creates the bundle |
| Publish to Maven Central | Uploads the bundle and waits until it is accepted for publishing |
| Create GitHub release | Creates the tag and the GitHub release from the changelog entry |
| Notify Slack | Posts the new version and its changelog entry, or the failure, to Slack |

The artifacts appear on Maven Central a few minutes after the workflow finishes.

Notify Slack reads the `SLACK_WEBHOOK_URL` secret and the `SLACK_CHANNEL_RELEASE` and
`SLACK_CHANNEL_BUILD` variables of the `release` environment. A release goes to the release
channel; a dry run or a failure goes to the build channel.

To post a message by hand, run **Notify Slack** from the Actions tab and enter the name, the
version and the changes. `dry_run` is on by default; turn it off to post to the release channel.

`notify-slack.yml` uses nothing else from this repository, so it can be copied to another one
as it is.

## Run the Release workflow by hand

**Release** can also be started from the Actions tab, on `master` only. To check everything
without releasing, leave all inputs as they are and run it: `dry_run` is on by default.

| Input | Default | Effect |
|---|---|---|
| `dry_run` | on | Build, sign and check the credentials. Nothing is uploaded or tagged, whatever `publish` and `github_release` say. |
| `tests` | on | Run the tests. |
| `publish` | on | Upload to Maven Central. |
| `github_release` | on | Create the tag and GitHub release. |
| `force` | off | Run even if the tag exists or the version is already on Maven Central. |

Use a dry run to check that the credentials still work, for example after they were rotated.

## Run it locally

Needs JDK 8, `gpg`, `zip`, `jq`, `curl`, and a logged-in `gh` for the last stage. Export the
credentials the Release workflow uses, under the same names.

```bash
tools/release/verify_credentials.sh         # check the credentials only
tools/release/release.sh --dry-run          # test, build, sign, verify; nothing is uploaded
tools/release/release.sh                    # the whole release of the current version
tools/release/release.sh publish release    # only the named stages
tools/release/release.sh --force publish    # upload even if already on Maven Central
```

Stages are `test`, `build`, `sign`, `verify`, `publish` and `release`. A local release publishes
whatever is checked out, so run it from an up-to-date `master`.

To prepare the version change without the Release PR workflow:

```bash
new=$(tools/release/next_version.sh patch)
tools/release/bump_version.sh "$new"
tools/release/update_changelog.sh "$new"
```

## When something goes wrong

A failed job can be re-run on its own: open the run and choose **Re-run failed jobs**. It uses
the same commit and keeps the results of the jobs that already passed.

| Situation | What to do |
|---|---|
| **Release PR** fails because the branch already exists | Run it again with `force`. This overwrites edits made on the branch. |
| New commits landed on `master` after the pull request was opened | Run **Release PR** again with the same version and `force`, or add the lines to the changelog by hand. |
| Test, Build or Sign failed | Nothing was published. Fix the cause and re-run the failed jobs. For a flaky test, just re-run. |
| Publish failed with a rejected bundle | Nothing was published. The job log shows the reason. Fix it and re-run the failed jobs. |
| Publish timed out waiting for validation | The upload may still go through. Wait until the version shows on Maven Central, then re-run the failed jobs; the upload is skipped and the release is created. |
| Published, but Create GitHub release failed | Re-run the failed jobs. |
| The tag exists, but the version is not on Maven Central | Run **Release** by hand with `dry_run` off, `github_release` off and `force` on. |
| The release notes are wrong | Edit the release on GitHub. |
| The version was merged, but the release must not go out | Cancel the run before the Publish job starts. Once uploaded, it cannot be stopped. |
| A broken version was published | It cannot be removed from Maven Central. Fix it and release a new version. |
