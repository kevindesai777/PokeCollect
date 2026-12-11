// swift-tools-version: 5.9
import PackageDescription
let package = Package(
  name: "com_posthog_posthog_kmp_1_0_0",
  platforms: [
    .iOS("15.0")
  ],
  products: [
    .library(
      name: "com_posthog_posthog_kmp_1_0_0",
      type: .none,
      targets: ["com_posthog_posthog_kmp_1_0_0"]
    )
  ],
  dependencies: [
    .package(
      url: "https://github.com/PostHog/posthog-ios.git",
      exact: "4.0.3"
    )
  ],
  targets: [
    .target(
      name: "com_posthog_posthog_kmp_1_0_0",
      dependencies: [
        .product(
          name: "PostHog",
          package: "posthog-ios"
        )
      ]
    )
  ]
)
