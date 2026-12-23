# Pioneer Master Sound Revive SDK notice

The repository and APK do not include the Pioneer Stellanova Master Sound
Revive native SDK. Its implementation is not source-auditable here, and this
repository has no signed manifest or license/provenance information that would
authorize redistribution.

The app accepts only exact byte-for-byte copies of the ARM binaries previously
present in this repository. Their pinned SHA-256 values are:

| ABI | SHA-256 |
| --- | --- |
| `armeabi-v7a` | `b9a1be3387cd16d066f1fd0c766545de0d8e51bb3c9ab76a0773ac64764a154a` |
| `arm64-v8a` | `5c3da849f7e71df6d884c63abc80c78e610c03ee5fb4d8cf965d9a65b02d4b73` |

On a supported ARM device, a listener may select one of these files. The app
checks both the ELF ABI and the matching SHA-256 value, then stores a read-only
copy in its private, non-backed-up app directory. Any other build or modified
file is rejected. A hash match proves byte identity with the pinned artifact;
it does not establish the artifact's publisher, license, or safety.

The file is executable native code, not a model, and runs with the app's
permissions. It is loaded only if the listener enables MSR and the output route
meets the capability checks.

This notice is not a license for any external SDK file.
