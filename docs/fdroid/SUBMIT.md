# Publishing Nota on F-Droid and IzzyOnDroid

Both read store texts and screenshots from `fastlane/metadata/android/`. Nota is GPL-3.0 (see `LICENSE`).

## 1. IzzyOnDroid — not submitted

Requests now go to https://codeberg.org/IzzyOnDroid/repodata/issues (the GitLab project is archived).
Their App Inclusion Policy rejects apps "fully or in part created by generative AI tools" and they label
submissions by LLM use. Nota is developed with AI coding agents, so we did not submit there (2026-12-03).
Users who want auto-updates outside F-Droid can use Obtainium (button on the website).

## 2. F-Droid (official repo, built from source by F-Droid)

**When:** F-Droid's Quality rule 6 asks for at least 3 months of active development (first commit
2026-11-24), unless the app already has users. Open the merge request on or after **2027-02-24**.

**Ready:** branch `nota` of https://gitlab.com/tehmazxelilov123/fdroiddata already contains
`metadata/com.xelilovth.nota.yml` (commit pinned by full hash, as the template requires). Before opening:
update `versionName`/`versionCode`/`commit` to the latest release, rebase the branch on upstream `master`,
then open a merge request into `fdroid/fdroiddata` titled `New app: Nota` and fill in the template
(reproducible builds: not enabled, because the F-Droid flavour differs from the GitHub APK; F-Droid signs).

1. Fork https://gitlab.com/fdroid/fdroiddata
2. Copy `docs/fdroid/com.xelilovth.nota.yml` to `metadata/com.xelilovth.nota.yml` in the fork.
3. Open a merge request titled `New app: Nota`. Fill in the template; mention the NonFreeNet anti-feature.
4. Reviewers may ask about the JitPack dependency (NewPipe Extractor, same as NewPipe) — answer in the MR.

F-Droid builds with `-Pnota.distribution=fdroid`: unsigned build (F-Droid signs), no update notice, usage stats opt-in.
Review usually takes a few weeks. New versions are picked up from git tags (`UpdateCheckMode: Tags`).
