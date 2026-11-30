# Privacy
Stored on device: app foreground sessions, estimated per-day short-video counts per app, and settings.

The optional AccessibilityService inspects a bounded accessibility hierarchy while Instagram, YouTube, or TikTok is foregrounded. This includes visible labels and content descriptions so the service can estimate whether the active feed item changed. Candidate labels are hashed in memory and discarded; they are not stored or transmitted. The service does not capture images, audio, or screen recordings. The in-memory Detection Lab log is cleared when the process ends.

Storage: app-private Room database, backups disabled. No accounts, ads, analytics SDKs, or network access (the app declares no INTERNET permission).
Deletion: Profile -> Delete all my data (also resets in-memory counter state), or uninstall.
