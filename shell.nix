{ pkgs ? import <nixpkgs> { config = { allowUnfree = true; android_sdk.accept_license = true; }; } }:
let
  sdk = (pkgs.androidenv.composeAndroidPackages {
    platformVersions = [ "35" ];
    buildToolsVersions = [ "35.0.0" ];
    toolsVersion = null;
    cmakeVersions = [];
  }).androidsdk;
in pkgs.mkShell {
  packages = [ pkgs.jdk17 sdk ];
  JAVA_HOME = pkgs.jdk17.home;
  ANDROID_HOME = "${sdk}/libexec/android-sdk";
  shellHook = ''
    export GRADLE_OPTS="''${GRADLE_OPTS:+$GRADLE_OPTS }-Dorg.gradle.project.android.aapt2FromMavenOverride=$ANDROID_HOME/build-tools/35.0.0/aapt2"
  '';
}
