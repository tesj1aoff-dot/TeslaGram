# TeslaGram

A personal third-party Telegram client for Android.

**Based on [exteraGram](https://github.com/exteraSquad/exteraGram)**, which is itself built on the
[official Telegram for Android sources](https://github.com/DrKLO/Telegram). TeslaGram is not exteraGram
and is not endorsed by its authors.

## License

GNU GPL v3 or later, with the additional terms in [ADDITIONAL_TERMS.md](ADDITIONAL_TERMS.md) that apply to
the exteraGram code.

## Building

Builds run automatically on GitHub Actions (`.github/workflows/build.yml`) for every push to `main`.
The APK is published under **Releases**.

The workflow needs three repository secrets (Settings → Secrets and variables → Actions):

| Secret              | What it is                                                  |
|---------------------|-------------------------------------------------------------|
| `TG_APP_ID`         | your `api_id` from https://my.telegram.org                  |
| `TG_APP_HASH`       | your `api_hash` from https://my.telegram.org                |
| `KEYSTORE_PASSWORD` | password of the signing key `TMessagesProj/config/teslagram.p12` |
