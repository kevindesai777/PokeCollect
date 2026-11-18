// The dev server is for this machine only.
//
// By default the Kotlin Gradle plugin also serves the whole project folder (so the browser can
// show Kotlin sources from the source maps), and webpack-dev-server listens on every network
// interface. Together that let anyone on the same Wi-Fi download files from the repo folder,
// keystore.properties and fastlane/.env included, while `wasmJsBrowserDevelopmentRun` ran.
//
// So: listen on localhost, and serve only build output (the compiled catalogue and index.html).
if (config.devServer) {
    config.devServer.host = "localhost";
    const statics = [].concat(config.devServer.static || []);
    config.devServer.static = statics.filter((entry) => {
        const dir = typeof entry === "string" ? entry : entry.directory;
        return String(dir).includes("/build/");
    });
}
