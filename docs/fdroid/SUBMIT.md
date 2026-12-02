# Publishing Nota on F-Droid and IzzyOnDroid

Both read store texts and screenshots from `fastlane/metadata/android/`. Nota is GPL-3.0 (see `LICENSE`).

## 1. IzzyOnDroid (fast, uses our signed GitHub APKs)

1. Sign in at https://gitlab.com and open https://gitlab.com/IzzyOnDroid/repo/-/issues/new
2. Title: `Nota (com.xelilovth.nota)`
3. Body (copy):

   > Please add Nota, a GPL-3.0 music player for local and online music.
   > Source: https://github.com/XelilovTh/Nota — signed APKs on GitHub Releases (tag `vX.Y.Z`, asset `Nota-vX.Y.Z.apk`).
   > Fastlane metadata in the repo. Network services: YouTube (NewPipe Extractor), Deezer charts, optional Gemini/Groq with the user's own key.
   > The GitHub build sends an anonymous daily ping (random install ID + version) that can be turned off in Settings; it is described in the app and at https://nota-web-xi.vercel.app/privacy

Izzy usually answers within days. Updates are picked up from new GitHub Releases automatically.

## 2. F-Droid (official repo, built from source by F-Droid)

1. Fork https://gitlab.com/fdroid/fdroiddata
2. Copy `docs/fdroid/com.xelilovth.nota.yml` to `metadata/com.xelilovth.nota.yml` in the fork.
3. Open a merge request titled `New app: Nota`. Fill in the template; mention the NonFreeNet anti-feature.
4. Reviewers may ask about the JitPack dependency (NewPipe Extractor, same as NewPipe) — answer in the MR.

F-Droid builds with `-Pnota.distribution=fdroid`: unsigned build (F-Droid signs), no update notice, usage stats opt-in.
Review usually takes a few weeks. New versions are picked up from git tags (`UpdateCheckMode: Tags`).
