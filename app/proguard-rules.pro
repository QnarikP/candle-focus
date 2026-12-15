# Google Play services, AdMob, UMP and Compose ship their own consumer rules.
# Add project-specific keep rules here if a release build crashes but debug does not.

# Credential Manager loads its Play Services provider by reflection.
-if class androidx.credentials.CredentialManager
-keep class androidx.credentials.playservices.** { *; }
