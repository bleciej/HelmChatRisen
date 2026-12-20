## Summary

<!-- What does this PR change and why? -->

## Related issue

<!-- Link the issue, e.g. Closes #123. Leave empty if not applicable. -->

## Type of change

- [ ] Bug fix
- [ ] Feature / improvement
- [ ] Refactor / cleanup (no behavior change)
- [ ] Documentation / build / release

## Testing

<!-- Describe how you verified the change. Include commands run and device/emulator checks. -->

- [ ] `./gradlew testDebugUnitTest`
- [ ] `./gradlew lintDebug`
- [ ] `./gradlew assembleDebug`
- [ ] Manual/device verification (describe below, or write N/A)

Manual verification:

## UI changes

<!-- If UI changed, attach screenshots or a short recording. Write N/A if not applicable. -->

## Checklist

- [ ] I kept the change focused and consistent with the existing project style.
- [ ] I preserved the motorcycle-optimized UX (high contrast, large touch targets, glove-friendly controls, audio-only).
- [ ] Any Jitsi configuration change remains audio-only and bandwidth-conscious.
- [ ] I updated `app/src/main/res/values/strings.xml` and translations when user-facing text changed (placeholders kept identical).
- [ ] I added/updated tests or previews when behavior/UI changed.
- [ ] I did not commit secrets, keystores, local SDK paths, or generated build outputs.
- [ ] I documented any manifest permission or foreground-service change.
