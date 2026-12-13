# Scripts

Run from anywhere; each script finds the repo root through git.

## version

| Script | Platform | Called by | What it does |
|---|---|---|---|
| `generateVersion.sh` / `.ps1` | any | `.gitlab-ci.yml` (`version`), manual | Runs GitVersion 6 (tool on PATH, `GITVERSION_BIN`, or Docker), applies `versionRules`, writes `version-<version>.txt`. Read-only apart from that file |
| `versionRules.sh` / `.ps1` | any | sourced by `generateVersion` | On `main` the newest X.Y.Z tag's patch plus the merge requests merged since it, on a branch that number `-<commits>`, a tagged commit is the tag |
| `updateVersion.sh` / `.ps1` | any | `.gitlab-ci.yml` (`build`), manual | Stamps the version into `pom.xml`. Changes the tree |
| `resetVersion.sh` / `.ps1` | any | manual | Puts `pom.xml` back to the committed `0.1.0`. Changes the tree |

A new MAJOR or MINOR comes only from pushing a tag (`git tag 0.2.0`); a tag X.Y.Z also publishes a release.
