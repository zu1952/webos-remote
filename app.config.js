const easProjectId = process.env.EAS_PROJECT_ID;
const appleTeamId = process.env.EXPO_APPLE_TEAM_ID;

module.exports = {
  expo: {
    name: "webOS Remote",
    slug: "webos-remote",
    version: "0.2.0",
    orientation: "portrait",
    platforms: ["ios"],
    ios: {
      bundleIdentifier: "dev.zu1952.webosremote",
      ...(appleTeamId ? { appleTeamId } : {}),
      supportsTablet: false,
      infoPlist: {
        ITSAppUsesNonExemptEncryption: false
      }
    },
    ...(easProjectId ? { extra: { eas: { projectId: easProjectId } } } : {})
  }
};
