# Bundled libraries

The `io.posidon` artifacts are no longer available from any public Maven repository,
so their sources are included here, at the commits this app was written against.

| Module | Upstream | Commit | License |
|---|---|---|---|
| `convenienceLib` | `lposidon/android.conveniencelib` | `c65a8cb` | Apache-2.0 |
| `launcherUtils` | `lposidon/android.launcherutil` | `14c528f` | Unlicense (added upstream in `cdf94b2`) |
| `loader` | `lposidon/android.loader` | `fe839a5` | Apache-2.0 |

Don't move `convenienceLib` or `launcherUtils` to upstream `22.0`: that release changed the
packages and API the app uses.
