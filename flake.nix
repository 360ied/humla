{
  description = "Humla Android development environment";

  inputs = {
    nixpkgs.url = "github:NixOS/nixpkgs/nixos-unstable";
    flake-utils.url = "github:numtide/flake-utils";
  };

  outputs = { self, nixpkgs, flake-utils }:
    flake-utils.lib.eachDefaultSystem (system:
      let
        pkgs = import nixpkgs {
          inherit system;
          config = {
            allowUnfree = true;
            android_sdk.accept_license = true;
          };
        };

        androidComposition = pkgs.androidenv.composeAndroidPackages {
          buildToolsVersions = [ "34.0.0" "35.0.0" ];
          platformVersions = [ "34" "35" "36" ];
          abiVersions = [ "x86_64" "arm64-v8a" ];
          includeNDK = true;
          useGoogleAPIs = false;
        };

        androidSdk = androidComposition.androidsdk;
        jdk = pkgs.jdk21;
      in
      {
        devShells.default = pkgs.mkShell {
          name = "humla-dev-shell";

          buildInputs = [
            jdk
            pkgs.gradle
            pkgs.protobuf
            pkgs.git
            pkgs.gnumake
            androidSdk
          ];

          JAVA_HOME = "${jdk.home}";
          ANDROID_HOME = "${androidSdk}/libexec/android-sdk";
          ANDROID_SDK_ROOT = "${androidSdk}/libexec/android-sdk";
          NDK_HOME = "${androidSdk}/libexec/android-sdk/ndk-bundle";

          shellHook = ''
            echo "Humla Development Environment Loaded"
            echo "Java Version: $(${jdk}/bin/java -version 2>&1 | head -n 1)"
            echo "ANDROID_HOME: $ANDROID_HOME"
          '';
        };
      }
    );
}
