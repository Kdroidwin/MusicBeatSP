# Master Sound Revive SDK binary notice

MusicBeatSP currently ships the following prebuilt native libraries for the
optional Pioneer Stellanova Master Sound Revive path:

| ABI | SHA-256 |
| --- | --- |
| `armeabi-v7a` | `b9a1be3387cd16d066f1fd0c766545de0d8e51bb3c9ab76a0773ac64764a154a` |
| `arm64-v8a` | `5c3da849f7e71df6d884c63abc80c78e610c03ee5fb4d8cf965d9a65b02d4b73` |

The repository does not contain source code, a signed release manifest, or
licensing/provenance metadata for these two binaries. They are therefore
treated as opaque, optional runtime inputs: the app loads them only when the
user enables MSR and the route meets the documented capability checks. Do not
claim that the binaries are auditable or redistribute them under an assumed
license. Before publishing a release, record the supplier, license terms, and
the exact upstream artifact that produced the hashes above.

This notice documents the current state; it is not a license for the binary.
