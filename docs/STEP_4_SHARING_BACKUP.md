# Step 4 — Offline document sharing and backup

- Customer account statement PDF generated locally and shared through Android Sharesheet. It includes customer identity, balance, and ledger history only; it excludes purchase costs and profit.
- Sales receipt PDF generated locally from saved sale and item snapshots, then shared through Android Sharesheet.
- These are dated snapshots, not live URLs. A live cross-device customer ledger would require an online server, which this project explicitly excludes.
- SAF folder selection with persisted URI permission. Backup archives are stored in the selected folder's Backups subfolder.
- ZIP archive includes the SQLite database and versioned manifest with SHA-256 digest. Up to eight generations are retained.
- Restore checks archive format, checksum, and SQLite integrity before replacing the database. A pre-restore copy is retained beside the database; if an external backup folder is authorized, a safety archive is written there first.
- Manual backup/restore controls are in Settings. Automatic backup is attempted at app launch and when the app moves to the background while folder access is valid.
- No server, network API, or INTERNET permission is added.

## Limitations
- Android may revoke folder access after uninstall or storage-provider changes; reselect the folder if required.
- After uninstall, user must choose a backup archive in Android's document picker; silent restore cannot be guaranteed.
- Automatic backup is event-triggered, not a scheduled job while force-stopped.
- Source has not yet been compiled or tested on-device. Workflow remains untriggered until all app steps are complete.
