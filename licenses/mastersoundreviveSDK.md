# Pioneer Master Sound Revive SDK notice

The repository and APK do not include the Pioneer Stellanova Master Sound
Revive native SDK. Its implementation is not source-auditable here, and this
repository has no signed manifest or license/provenance information that would
authorize redistribution.

On a supported ARM device, a listener may explicitly select a compatible
native `.so` file from a source they trust. The app checks the ELF ABI and
stores a read-only copy in its private, non-backed-up app directory. The file
is executable native code, not a model, and runs with the app's permissions.
The app cannot verify its provider or safety. It is loaded only if the listener
enables MSR and the output route meets the capability checks.

This notice is not a license for any external SDK file.
