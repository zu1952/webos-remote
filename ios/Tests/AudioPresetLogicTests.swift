import XCTest
@testable import SmartTVRemote

final class AudioPresetLogicTests: XCTestCase {
    private let twoPresets = [
        AudioOutputPreset(id: "tv", name: "TV", icon: .tv, outputId: "tv_speaker"),
        AudioOutputPreset(id: "hp", name: "Headphones", icon: .headphones, outputId: "bt_soundbar")
    ]

    private let fourPresets = [
        AudioOutputPreset(id: "tv", name: "TV", icon: .tv, outputId: "tv_speaker"),
        AudioOutputPreset(id: "hp", name: "Headphones", icon: .headphones, outputId: "bt_soundbar"),
        AudioOutputPreset(id: "sb", name: "Soundbar", icon: .soundbar, outputId: "external_arc"),
        AudioOutputPreset(id: "ht", name: "Home Theater", icon: .homeTheater, outputId: "external_optical")
    ]

    func testCycleNextPresetTwoTabs() {
        XCTAssertEqual(AudioPresetLogic.cycleNextPreset(presets: twoPresets, currentSoundOutput: "tv_speaker")?.outputId, "bt_soundbar")
        XCTAssertEqual(AudioPresetLogic.cycleNextPreset(presets: twoPresets, currentSoundOutput: "bt_soundbar")?.outputId, "tv_speaker")
        XCTAssertEqual(AudioPresetLogic.cycleNextPreset(presets: twoPresets, currentSoundOutput: "unknown")?.outputId, "tv_speaker")
        XCTAssertNil(AudioPresetLogic.cycleNextPreset(presets: [], currentSoundOutput: "tv_speaker"))
    }

    func testCycleNextPresetFourTabsWrapsAround() {
        XCTAssertEqual(AudioPresetLogic.cycleNextPreset(presets: fourPresets, currentSoundOutput: "tv_speaker")?.outputId, "bt_soundbar")
        XCTAssertEqual(AudioPresetLogic.cycleNextPreset(presets: fourPresets, currentSoundOutput: "bt_soundbar")?.outputId, "external_arc")
        XCTAssertEqual(AudioPresetLogic.cycleNextPreset(presets: fourPresets, currentSoundOutput: "external_arc")?.outputId, "external_optical")
        XCTAssertEqual(AudioPresetLogic.cycleNextPreset(presets: fourPresets, currentSoundOutput: "external_optical")?.outputId, "tv_speaker")
    }

    func testActiveAndNextPresetHandlesMatchesAndFallback() {
        let pairAtSb = AudioPresetLogic.activeAndNextPreset(presets: fourPresets, currentSoundOutput: "external_arc")!
        XCTAssertEqual(pairAtSb.activeIndex, 2)
        XCTAssertEqual(pairAtSb.active.id, "sb")
        XCTAssertEqual(pairAtSb.next.id, "ht")

        let pairUnknown = AudioPresetLogic.activeAndNextPreset(presets: fourPresets, currentSoundOutput: "other")!
        XCTAssertEqual(pairUnknown.activeIndex, 0)
        XCTAssertEqual(pairUnknown.active.id, "tv")
        XCTAssertEqual(pairUnknown.next.id, "hp")
    }

    func testBluetoothFallbackAndBadge() {
        let freePresets = [
            AudioOutputPreset(id: "tv", name: "TV", icon: .tv, outputId: "tv_speaker"),
            AudioOutputPreset(id: "hp", name: "Headphones", icon: .headphones, outputId: "headphone")
        ]
        XCTAssertEqual(AudioPresetLogic.cycleNextPreset(presets: freePresets, currentSoundOutput: "bt_soundbar")?.outputId, "tv_speaker")
        let activeBt = AudioPresetLogic.activeAndNextPreset(presets: freePresets, currentSoundOutput: "bt_soundbar")!
        XCTAssertEqual(activeBt.activeIndex, 1)
        XCTAssertEqual(activeBt.active.id, "hp")
        XCTAssertTrue(AudioPresetLogic.shouldShowBluetoothBadge(preset: freePresets[1], currentSoundOutput: "bt_soundbar", isActivePreset: true))
        XCTAssertFalse(AudioPresetLogic.shouldShowBluetoothBadge(preset: freePresets[1], currentSoundOutput: "headphone", isActivePreset: true))
        XCTAssertFalse(AudioPresetLogic.shouldShowBluetoothBadge(preset: freePresets[1], currentSoundOutput: "tv_speaker", isActivePreset: false))
        XCTAssertEqual(AudioPresetLogic.fallbackOutputFor(presets: freePresets, targetPreset: freePresets[1]), "bt_soundbar")
        XCTAssertNil(AudioPresetLogic.fallbackOutputFor(presets: freePresets, targetPreset: freePresets[0]))

        let proWithBt = [
            AudioOutputPreset(id: "tv", name: "TV", icon: .tv, outputId: "tv_speaker"),
            AudioOutputPreset(id: "hp", name: "Headphones", icon: .headphones, outputId: "headphone"),
            AudioOutputPreset(id: "bt", name: "BT Headphones", icon: .headphones, outputId: "bt_soundbar")
        ]
        XCTAssertNil(AudioPresetLogic.fallbackOutputFor(presets: proWithBt, targetPreset: proWithBt[1]))
        XCTAssertTrue(AudioPresetLogic.shouldShowBluetoothBadge(preset: proWithBt[2], currentSoundOutput: "tv_speaker", isActivePreset: false))
    }

    func testApplyUpdateAutoRenamesDefaultNameOnIconChange() {
        let initial = [
            AudioOutputPreset(id: "tv", name: AudioPresetLogic.defaultName(for: .tv), icon: .tv, outputId: "tv_speaker"),
            AudioOutputPreset(id: "hp", name: AudioPresetLogic.defaultName(for: .headphones), icon: .headphones, outputId: "headphone")
        ]
        let updated = AudioPresetLogic.applyUpdate(presets: initial, id: "hp", icon: .speaker)
        XCTAssertEqual(updated[1].icon, .speaker)
        XCTAssertEqual(updated[1].name, AudioPresetLogic.defaultName(for: .speaker))
        XCTAssertEqual(updated[0].name, initial[0].name)
    }

    func testApplyUpdatePreservesCustomNameOnIconChange() {
        let initial = [
            AudioOutputPreset(id: "tv", name: "TV", icon: .tv, outputId: "tv_speaker"),
            AudioOutputPreset(id: "sp", name: "Bedroom Speakers", icon: .headphones, outputId: "headphone")
        ]
        let updated = AudioPresetLogic.applyUpdate(presets: initial, id: "sp", icon: .speaker)
        XCTAssertEqual(updated[1].icon, .speaker)
        XCTAssertEqual(updated[1].name, "Bedroom Speakers")
    }

    func testApplyUpdateSwapsOutputsWhenAssignedToAnotherPreset() {
        let initial = [
            AudioOutputPreset(id: "tv", name: "TV", icon: .tv, outputId: "tv_speaker"),
            AudioOutputPreset(id: "sp", name: "Speakers", icon: .speaker, outputId: "headphone")
        ]
        let updated = AudioPresetLogic.applyUpdate(presets: initial, id: "sp", outputId: "tv_speaker")
        XCTAssertEqual(updated[0].outputId, "headphone")
        XCTAssertEqual(updated[1].outputId, "tv_speaker")
    }

    func testBluetoothOutputDoesNotMatchSpeakerRepurposedHeadphone() {
        let presets = [
            AudioOutputPreset(id: "tv", name: "TV", icon: .tv, outputId: "tv_speaker"),
            AudioOutputPreset(id: "sp", name: "Speakers", icon: .speaker, outputId: "headphone")
        ]
        XCTAssertNil(AudioPresetLogic.matchingPresetIndex(presets: presets, currentSoundOutput: "bt_soundbar"))
        XCTAssertNil(AudioPresetLogic.fallbackOutputFor(presets: presets, targetPreset: presets[1]))
    }

    func testIsBluetoothOutputMatchesKnownIds() {
        XCTAssertTrue(AudioPresetLogic.isBluetoothOutput("bt_soundbar"))
        XCTAssertTrue(AudioPresetLogic.isBluetoothOutput("bluetooth"))
        XCTAssertTrue(AudioPresetLogic.isBluetoothOutput("bt_headphone"))
        XCTAssertFalse(AudioPresetLogic.isBluetoothOutput("headphone"))
        XCTAssertFalse(AudioPresetLogic.isBluetoothOutput("tv_speaker"))
    }
}
