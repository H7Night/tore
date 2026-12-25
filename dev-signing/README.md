# Shared Android development signing

Tore Debug builds use the committed shared development key. Hackqing, MihealthReader, and screentime-tracker use the same key. A Debug APK from any developer can update a Tore Debug build signed with this certificate.

The key is public and intended for development. Release builds use the separate release signing configuration. Export a backup before migrating an installed Tore Debug build signed with a different certificate, then reinstall and restore from that backup.
