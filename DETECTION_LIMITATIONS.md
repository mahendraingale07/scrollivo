# Detection limitations (V0.2)

## Time (UsageStatsManager): officially supported
Foreground start/stop per app. Instagram or YouTube time is app time, not Reels/Shorts time. Sessions are reconstructed (min 3s, same-app gaps <=30s merged unless a lock intervened, 4h cap, inferred ends flagged).

## Short-video counts (AccessibilityService): experimental, unvalidated
- Candidate item labels exposed by the accessibility tree are hashed in memory and used only as an ephemeral identity hint. Raw text and descriptions are not logged or saved. Labels are not guaranteed to be unique or present.
- The first candidate and every changed candidate must remain stable for 600ms and be observed again before one count is added. Repeated events with the active candidate do not count. Items already counted in the current feed visit are remembered; scrolling back and re-watching them does not increase the count. Leaving the feed clears this memory.
- A structural comments-panel signal suppresses the viewer context. A 250ms exit recheck absorbs brief hierarchy transitions; an unreadable hierarchy hides the counter immediately. The context gate is separate from session counting.
- The initial item is counted after the viewer context is confirmed and its candidate label remains stable for 600ms.
- Repeated accessibility events describing the active candidate are ignored. A changed label is only counted after a confirmed feed scroll and 600ms of stabilization; a label change alone does not create a new viewing session.
- Advertisements (items with labels like "Sponsored" or "Ad") are detected and excluded from the count.
- TikTok retains the previous scroll-event estimate because it is a short-video-first app and its accessibility hierarchy is not treated as equivalent to Instagram or YouTube.
- View IDs and accessibility labels can change between app versions, A/B tests, locales, and devices. If the hierarchy provides no useful candidate labels, Scrollivo intentionally does not infer a new video from scroll movement alone.
- Android accessibility events do not guarantee a unique video ID, nor do they guarantee that every item transition is reported. Fast transitions may be skipped, and a changing or missing accessibility label may cause an undercount or (rarely) a false transition.
- OEM battery managers can stop the service; multiple profiles and cloned app packages are unsupported.
- Accuracy is unknown. No device validation has been performed, so no accuracy figure is claimed. The UI labels counts "Estimated".

## Validate
Enable the service and Detection Lab, then compare a deliberate sequence of feed entries/swipes with the dashboard. For diagnosis, filter Logcat by `SCROLLIVO_VIDEO_DETECTOR`; inspect foreground, context states, feed detection/loss, candidate stabilization, confirmed sessions, duplicate suppression, and uncertainty. Record Android, Instagram/YouTube versions, and device model.

## Privacy and policy
The service receives window state/content and scroll events to maintain feed state. It reads bounded accessibility hierarchy metadata only while Instagram, YouTube, or TikTok is foregrounded. Short-video candidate labels are hashed in memory and discarded with the active visit. No text, descriptions, or video identities are persisted or uploaded; daily per-platform totals are the only stored short-video data. Google Play restricts AccessibilityService use to accessibility tools unless it meets strict disclosure and policy criteria; a Play listing with this feature needs a policy review before submission. Sideloaded/personal builds are unaffected.

## Not used
Root, private APIs, network inspection, screen capture, or OCR.
