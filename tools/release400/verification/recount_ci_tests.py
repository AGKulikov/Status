#!/usr/bin/env python3
"""Independently recount existing CI reports; never execute application tests.

Inputs are extracted artifacts. Paths in the public result are relative and no test
stdout/stderr is copied. The two artifact report copies must match byte for byte.
"""
import argparse
from collections import Counter
import hashlib
import json
from pathlib import Path
import re
import xml.etree.ElementTree as ET
from zipfile import ZipFile

COUNTERS = ('tests', 'failures', 'errors', 'skipped')
REQUIRED_REGRESSION_TESTS = (
    'test_cluster_cold_lease.ClusterColdLeaseTest.test_hidden_panel_cannot_republish',
    'test_dim_uart_recording.DimUartRecordingTest.test_capture_owner_and_cancellation',
    'test_lan_core_replay.LanCoreReplay.test_browser_file_groups',
    'test_ancs_attempt_recovery.AncsAttemptRecoveryReplay.test_slow_133_after_two_calls_is_bounded_and_revocable',
    'test_boot_dispatch.BootDispatch.test_locked_boot_marks_dim_before_the_worker_can_start',
    'test_boot_dispatch.BootDispatch.test_renewal_process_is_private_and_only_present_with_the_module',
    'test_direct_guidance_wiring.DirectGuidanceWiring.test_vehicle_sample_is_shared_and_time_ordered',
    'test_hud_factory_placement.HudFactoryPlacementTest.test_evening_cursor_tail_mask_and_real_obstacles',
    'test_navigation_startup_candidate.NavigatorStartupReleaseTest.test_400_requires_current_bridge_identity_and_exact_published_previous',
    'test_hud_factory_placement.HudFactoryPlacementTest.test_first_hud_layout_can_finish_across_20m_only_while_uninterrupted',
    'test_hud_joint.JointPlacementTest.test_countdown_does_not_double_charge_identical_live_position',
    'test_hud_joint.JointPlacementTest.test_first_image_rechecks_room_before_use',
    'test_hud_joint.JointPlacementTest.test_measured_lane_body_and_full_reservation',
    'test_hud_joint.JointPlacementTest.test_preview_only_affects_this_pass_and_does_not_veto',
    'test_hud_joint.JointPlacementTest.test_timer_crossing_new_side_arm_can_move_but_cannot_be_ignored',
    'test_hud_side_corridor.HudSideCorridorTest.test_hud_only_guards_body_and_full_arm_until_publication',
    'test_hud_side_pixels.HudSidePixelTest.test_split_pixels_and_anchor',
    'test_map_layout_scheduling.MapLayoutSchedulingTest.test_aggregate_light_handoff_can_disconnect_only_after_layout',
    'test_navigation_startup_candidate.NavigatorStartupReleaseTest.test_399_requires_current_bridge_identity_and_exact_published_previous',
    'test_phone_notification_snapshot.PhoneNotificationSnapshotTest.test_disconnect_clears_without_stale_reentry',
    'test_phone_notification_snapshot.PhoneNotificationSnapshotTest.test_empty_snapshot_clears_value_without_arrival_or_replay',
    'test_phone_notification_snapshot.PhoneNotificationSnapshotTest.test_malformed_payloads_and_lock_rejections_are_still_reported',
    'test_traffic_light_handoff.TrafficLightHandoffTest.test_missingPositionOrIdentity',
    'test_traffic_light_handoff.TrafficLightHandoffTest.test_reverseVertexAndDistinctIds',
    'test_traffic_light_handoff.TrafficLightHandoffTest.test_vertexHandoffAndReservation',
    'test_hud_factory_placement.HudFactoryPlacementTest.test_four_destination_projections_and_first_close_turn',
    'test_navigation_mod_tools.NavigationModToolsTest.test_hud_renderer_forbids_native_navigation_layer_on_external_map',
    'test_navigation_startup_candidate.NavigatorStartupReleaseTest.test_397_requires_current_bridge_identity_and_exact_published_previous',
    'test_navigation_startup_candidate.NavigatorStartupReleaseTest.test_398_requires_current_bridge_identity_and_exact_published_previous',
    'test_navigation_startup_candidate.NavigatorStartupReleaseTest.test_397_only_advances_over_exact_stable_and_signed_candidate',
    'test_hud_factory_placement.HudFactoryPlacementTest.test_timer_and_lanes_respect_each_reservation_and_route',
    'test_hud_factory_placement.HudFactoryPlacementTest.test_same_side_remeasured_on_hud_and_cluster',
    'test_hud_factory_placement.HudFactoryPlacementTest.test_hud_profile_preserves_existing_scenarios',
    'test_hud_factory_placement.HudFactoryPlacementTest.test_morning_hud_right_exit_respects_lights_and_available_space',
    'test_music_bootstrap_replay.MusicBootstrapReplayTest.test_reply_lifecycle',
    'test_turn_relocation.TestTurnRelocation.test_relocate_after_callback_once_and_revalidate_every_reservation',
    'test_navigation_startup_candidate.NavigatorStartupReleaseTest.test_396_requires_current_bridge_identity_and_exact_published_previous',
    'test_map_layout_scheduling.MapLayoutSchedulingTest.test_following_turn_requires_fresh_unique_route_and_one_complete_pass',
    'test_hud_factory_placement.HudFactoryPlacementTest.test_adjacent_21m_turn_rechecks_actual_footprint_and_20m_deadline',
    'test_ancs_c5_priority.AncsC5PriorityReplay.test_field394_pending_ancs_and_owner_teardown_preempt_c5_retry',
    'test_ancs_c5_priority.AncsC5PriorityReplay.test_field394_persistent_busy_still_caps_writes_and_preserves_ancs',
    'test_ancs_c5_priority.AncsC5PriorityReplay.test_field394_short_busy_recovers_latest_state_without_quarantine',
    'test_ancs_attempt_recovery.AncsAttemptRecoveryReplay.test_replacement_394_presence_during_enrollment_is_bounded_by_registration',
    'test_ancs_startup.AncsStartupReplay.test_field394_broadcast_crossing_needs_proven_start_inside_closed_gate',
    'test_map_balloon_caption.MapBalloonCaptionTest.test_factory_omits_only_blank_captions',
    'test_hud_factory_placement.HudFactoryPlacementTest.test_hud_evening_overlay_and_destination_with_complete_geometry',
    'test_hud_factory_placement.HudFactoryPlacementTest.test_hud_75m_diagonal_clears_fixed_route_light',
    'test_hud_factory_placement.HudFactoryPlacementTest.test_hud_145m_switch_before_app_and_camera_conflict',
    'test_music_bootstrap_replay.MusicBootstrapReplayTest.test_replay',
    'test_hud_factory_placement.HudFactoryPlacementTest.test_intermediate_factory_leg_requires_actual_native_bounds',
    'test_instrument_wake_ownership.InstrumentIgnitionReplayTest.test_repeated_watch_cannot_rearm_previous_drive_or_release_live_parking_hold',
    'test_instrument_wake_ownership.InstrumentWakeOwnershipTest.test_already_live_panel_against_lower_oem_tasks_and_priority_changes',
    'test_hud_factory_placement.HudFactoryPlacementTest.test_anticipate_movement_and_coordinate_signals',
    'test_ancs_attempt_recovery.AncsAttemptRecoveryReplay.test_389_repeated_timeouts_wait_for_enrolled_presence',
    'test_ancs_attempt_recovery.AncsAttemptRecoveryReplay.test_repeated_timeout_scan_keeps_late_and_presence_driven_success',
    'test_ancs_attempt_recovery.AncsAttemptRecoveryReplay.test_repeated_timeout_scan_fallback_and_radio_fences',
    'test_music_wave_provenance_capture.MusicWaveProvenanceCaptureTest.test_production_recovery_requires_applied_queue_across_default_network_change',
    'test_route_turn_progress.RouteTurnProgressTest.test_crossings_and_15km',
    'test_navigation_startup_candidate.NavigatorStartupReleaseTest.test_390_requires_current_bridge_identity_and_exact_published_previous',
    'test_navigation_startup_candidate.NavigatorStartupReleaseTest.test_391_requires_current_bridge_identity_and_exact_published_previous',
    'test_navigation_startup_candidate.NavigatorStartupReleaseTest.test_392_requires_current_bridge_identity_and_exact_published_previous',
    'test_navigation_startup_candidate.NavigatorStartupReleaseTest.test_393_requires_current_bridge_identity_and_exact_published_previous',
    'test_navigation_startup_candidate.NavigatorStartupReleaseTest.test_394_requires_current_bridge_identity_and_exact_published_previous',
    'test_navigation_startup_candidate.NavigatorStartupReleaseTest.test_395_requires_current_bridge_identity_and_exact_published_previous',
    'test_journal_async.JournalAsyncTest.test_bluetoothEvidenceFollowsOriginalRecordingSession',
    'test_journal_async.JournalAsyncTest.test_operationHistorySurvivesNoiseAndRespectsClear',
    'test_ancs_attempt_recovery.AncsAttemptRecoveryReplay.test_rejected_early_replacement_wake_preserves_initial_call',
    'test_ancs_attempt_recovery.AncsAttemptRecoveryReplay.test_confirmed_replacement_388_timings_and_early_presence',
    'test_ancs_attempt_recovery.AncsAttemptRecoveryReplay.test_no_early_reassert_after_receipt_or_without_registration_proof',
    'test_ancs_attempt_recovery.AncsAttemptRecoveryReplay.test_early_replacement_preserves_133_retry_and_radio_fences',
    'test_hud_factory_placement.HudFactoryPlacementTest.test_measured_body_height_and_longer_stock_leg',
    'test_primary_turn_placemark.TestPrimaryTurnPlacemark.test_exact_texture_position_and_lane_replacement',
    'test_primary_turn_observer.PrimaryTurnObserverTest.test_crowded_edge_trial_budget',
    'test_route_annotation_anchor.RouteAnnotationAnchorTest.test_publisher_route_annotation_anchors',
    'test_route_annotation_anchor.RouteAnnotationAnchorTest.test_current_anchor_delta_diagnostic',
    'test_turn_card_source_integration.TurnCardSourceIntegrationTest.test_publisher_anchor_opens_live_card_at_actual_route_turn',
    'test_turn_card_admission_diagnostics.CardAdmissionDiagnosticsTest.test_pending_field_owners_report_distance_age_without_binding',
    'test_turn_card_admission_diagnostics.CardAdmissionDiagnosticsTest.test_mixed_placement_texture_is_never_admitted',
    'test_primary_turn_observer.PrimaryTurnObserverTest.test_complete_upper_edge_artwork_and_competing_turns',
    'test_turn_card_source_integration.TurnCardSourceIntegrationTest.test_upper_edge_handoff_publishes_live_card',
    'test_ancs_attempt_recovery.AncsAttemptRecoveryReplay.test_persistent_133_requires_fresh_connectable_exact_bond',
    'test_ancs_attempt_recovery.AncsAttemptRecoveryReplay.test_persistent_133_scanner_failure_retains_bounded_fallback',
    'test_navigation_startup_candidate.NavigatorStartupReleaseTest.test_385_requires_current_bridge_identity_and_exact_published_previous',
    'test_guidance_turn.GuidanceTurnTest.test_guidance_selection',
    'test_direct_guidance_wiring.DirectGuidanceWiring.test_publisher_drives_both_destinations_without_primary_observer',
    'test_direct_guidance_wiring.DirectGuidanceWiring.test_no_display_read_in_command_path',
    'test_direct_turn_command.DirectTurnCommandTest.test_direct_command_without_texture',
    'test_direct_turn_command.DirectTurnCommandTest.test_direct_rounded_distance_excludes_both_neighbours',
    'test_direct_card_consumer.DirectCardConsumerTest.test_unused_command_precedes_guidance_by_eighty_milliseconds',
    'test_direct_card_consumer.DirectCardConsumerTest.test_matched_fixed_runner_up_cannot_supply_a_later_turn',
    'test_command_resources.CommandResourcesTest.test_primary_and_following_geometry',
    'test_direct_card_consumer.DirectCardConsumerTest.test_hidden_transition_twenty_two_seconds_both_consumers',
    'test_direct_card_consumer.DirectCardConsumerTest.test_same_arrow_and_distance_never_rebind_across_turn_or_route',
    'test_direct_card_consumer.DirectCardConsumerTest.test_native_lanes_and_live_distance_without_a_surface',
    'test_ancs_attempt_recovery.AncsAttemptRecoveryReplay.test_single_call_probe_after_two_slow_133s',
    'test_ancs_attempt_recovery.AncsAttemptRecoveryReplay.test_single_call_probe_preserves_fast_retry_and_boundaries',
    'test_navigation_startup_candidate.NavigatorStartupReleaseTest.test_386_requires_current_bridge_identity_and_exact_published_previous',
    'test_navigation_startup_candidate.NavigatorStartupReleaseTest.test_387_requires_current_bridge_identity_and_exact_published_previous',
    'test_navigation_startup_candidate.NavigatorStartupReleaseTest.test_388_requires_current_bridge_identity_and_exact_published_previous',
    'test_navigation_startup_candidate.NavigatorStartupReleaseTest.test_389_requires_current_bridge_identity_and_exact_published_previous',
    'test_route_factory_auxiliary.RouteFactoryAuxiliaryTest.test_route_owned_auxiliary_and_fallback',
    'test_ancs_attempt_recovery.AncsAttemptRecoveryReplay.test_replacement_scan_has_eight_second_fallback_and_accepts_early_advertisement',
    'test_ancs_connection_cache.AncsConnectionCacheTests.test_pre_link_133_does_not_refresh_cache',
    'test_ancs_connection_cache.AncsConnectionCacheTests.test_pre_link_133_preserves_invalid_handle_history',
    'test_route_factory.RouteFactoryTest.test_route_factory_without_tablet',
    'test_route_factory_visibility.RouteFactoryVisibilityTest.test_map_readiness_never_suppresses_either_current_card',
)
REQUIRED_ANDROID_TESTS = (
    ('dezz.status.widget.backup.SnapshotBarrierTest', 'serviceTransitionAndSnapshotNeverInterleaveAndBothCanRetry'),
    ('dezz.status.widget.backup.SnapshotBarrierTest', 'busyMaintenanceReleasesServiceReservation'),
    ('dezz.status.widget.backup.SnapshotBarrierTest', 'changingRecoverySettingsAndUnfinishedTransitionsRejectSnapshot'),
    ('dezz.status.widget.backup.BackupStorageIntegrationTest', 'restoreBeforeServiceEntryAndUndoAfterExitDoNotReplayLocalRecords'),
    ('dezz.status.widget.backup.BackupStorageIntegrationTest', 'oldOrMissingPinCannotReplaceActiveServiceExitCodeOnApplyOrUndo'),
    ('dezz.status.widget.backup.BackupStorageIntegrationTest', 'inactiveServiceModeStillRestoresConfiguredPin'),
    ('dezz.status.widget.backup.BackupTransactionTest', 'oldFullUndoPointCannotRestoreRevokedTrustOrEraseLaterServiceState'),
    ('dezz.status.widget.backup.BackupTransactionTest', 'recoveryOfInterruptedApplyPreservesNewLocalDecisions'),
    ('dezz.status.widget.backup.HelperBackupExportTest', 'automaticArchiveRoundTripAndUndoKeepCurrentFilesAndGrants'),
    ('dezz.status.widget.transfer.HelperBackupRouteTest', 'serviceModeDrainsAbandonedStagingWithoutRevokingHelper'),
    ('dezz.status.widget.transfer.HelperBackupRouteTest', 'realResponseCanBeDecryptedAndTruncationNeverEnqueuesRestore'),
    ('dezz.status.widget.servicemode.ServiceModeFactoryTest', 'mergedGeelyManifestHasNoOrdinaryEntryOutsideFactory'),
    ('dezz.status.widget.servicemode.ServiceModeFactoryTest', 'futureComponentsAreDeniedWithoutLoadingTheirClasses'),
    ('dezz.status.widget.servicemode.ServiceModeBatchTest', 'unselectedNatroNeverChangesOnSuccessOrFailure'),
    ('dezz.status.widget.servicemode.ServiceResumeTest', 'optionalFailureNeverPreventsRecoveryOfOtherServices'),
    ('ru.natro.renewallab.VaultTest', 'suspensionBlocksRestartWithoutChangingStoredConsent'),
    ('dezz.status.widget.transfer.DriveHostTest', 'actualTlsPairBrowseUploadDownloadAndRevoke'),
    ('dezz.status.widget.transfer.DriveHostTest', 'oneUseExpiryAndIndependentGrant'),
    ('dezz.status.widget.transfer.DriveStoreTest', 'streamingRoundTripEditsAndMovesKeepConflictingFiles'),
    ('dezz.status.widget.transfer.DriveStoreTest', 'rootsAndReadOnlyMountAreCheckedOnEveryCall'),
    ('dezz.status.widget.transfer.DriveStoreTest', 'interruptedAndRevokedTransfersDoNotReplaceTheOriginal'),
    ('dezz.status.widget.transfer.DriveStoreTest', 'rejectsTraversalAliasesProtectedAndroidAndLinks'),
    ('dezz.status.widget.instrument.InstrumentWakeRecoveryTest', 'kx11ColdBoot399DefersFirstCommandButKeepsListening'),
    ('dezz.status.widget.instrument.InstrumentWakeRecoveryTest', 'lateDriveAndPriorityReleaseResumeExactlyOnceInEitherOrder'),
    ('dezz.status.widget.launcher.BootPlayPermitTest', 'wifiLostDuringPrepareWaitsUntilSamePlanIsOnlineAgain'),
    ('dezz.status.widget.phone.transport.v2.AndroidCentralRouteTest', 'changedAfterHello242CannotPromoteAnEmptyGraphOrForgetRefusal'),
    ('dezz.status.widget.phone.transport.v2.AncsConnectionAttemptV2Test', 'firstBinderReceiptWinsEvenAfterEarlierReassertions'),
    ('dezz.status.widget.backup.BackupDefaultsMigrationTest', 'restores399AndOlderDefaultsOn400WithoutMutatingRejectedSnapshots'),
    ('ru.natro.renewallab.VaultTest', 'oneDeviceRecordIsEncryptedAndNeverExported'),
    ('ru.natro.renewallab.VaultTest', 'concurrentCheckpointAndRevocationCannotResurrectSession'),
    ('ru.natro.renewallab.VaultTest', 'corruptionOrLossOfKeyDoesNotBecomeEmptyConsent'),
    ('dezz.status.widget.backup.BackupDefaultsMigrationTest', 'restores398AndOlderDefaultsOn399WithoutMutatingRejectedSnapshots'),
    ('dezz.status.widget.files.FileManagerScreenTest', 'receivedApkRefreshesOpenRecentsAndLaunchesWithOriginalName'),
    ('dezz.status.widget.files.FileManagerScreenTest', 'recentPhoneApkLocatesExactDuplicateAndPastesWithoutTransferId'),
    ('dezz.status.widget.phone.transport.v2.AndroidCentralRouteTest', 'hello242ThenAppleOnlyThenRestoredHelperNeedsFreshProofBeforeDelivery'),
    ('dezz.status.widget.instrument.InstrumentWakeRecoveryTest', 'bootWithdrawalAndLateDimRestartRequestEvidenceWithoutGrantOrLaunch'),
    ('dezz.status.widget.files.PhoneFilesTest', 'completedTransfersAppearOnceAcrossBothRootsAndRemainCopyable'),
    ('dezz.status.widget.files.PhoneFilesTest', 'historyDoesNotExposePartialsForeignFilesOrSymlinks'),
    ('dezz.status.widget.backup.BackupDefaultsMigrationTest', 'restores396AndOlderDefaultsOn397WithoutMutatingRejectedSnapshots'),
    ('dezz.status.widget.settings.SettingsHudInteractionTest', 'hudSignPresetChangesOnlyTwoSlidersInTheEditableDraft'),
    ('dezz.status.widget.navigation.StockManeuverPackageTest', 'distanceOnlyHudStillRequiresInstalledTrustedNavigator'),
    ('dezz.status.widget.navigation.NavigationSignAppearanceTest', 'savedHudSizesAreAbsoluteIncludingThePreviousDefaults'),
    ('dezz.status.widget.navigation.NavigationSignAppearanceTest', 'onlyMissingHudSignScalesUseTheNewSizes'),
    ('dezz.status.widget.navigation.NavigationSignAppearanceTest', 'oldConfigurationKeepsNativeAppearance'),
    ('dezz.status.widget.navigation.HudFixedCardTest', 'suppressedOrAbsentArrowNeverGetsGuessedFromLanes'),
    ('dezz.status.widget.navigation.HudFixedCardTest', 'sameTurnKeepsItsArrowWhenLanesAppearChangeAndClear'),
    ('dezz.status.widget.navigation.HudFixedCardTest', 'projectionNeverRevivesHiddenInvalidOrLegacyData'),
    ('dezz.status.widget.navigation.HudFixedCardTest', 'noEmptyMainRowWhenOnlyLanesAreAvailable'),
    ('dezz.status.widget.navigation.HudFixedCardTest', 'nextManeuverNumbersAndBothSignRowsSurvive'),
    ('dezz.status.widget.navigation.HudFixedCardTest', 'laneOnlyRowDisappearsWithoutAlteringTheSharedCommand'),
    ('dezz.status.widget.hud.HudManeuverDistanceTest', 'styledWidthIsUsedForAutoSizingAndForRendering'),
    ('dezz.status.widget.hud.HudManeuverDistanceTest', 'onlyRussianMetricSuffixChangesAndDigitsKeepTheBaseline'),
    ('dezz.status.widget.hud.HudManeuverDistanceTest', 'fixedAndAutoSizedHudKeepTheSameArrowInAllFourLayouts'),
    ('dezz.status.widget.hud.HudManeuverDistanceTest', 'actualPixelsKeepLargeDigitsAndSmallerUnitOnSameLine'),
    ('dezz.status.widget.backup.BackupDefaultsMigrationTest', 'restores395AndOlderDefaultsOn396WithoutMutatingRejectedSnapshots'),
    ('dezz.status.widget.phone.transport.v2.EnrolledConnectionRecoveryV2Test', 'staleSignalRejectedCallAndStaleOperationLeaveNormalWait'),
    ('dezz.status.widget.phone.transport.v2.EnrolledConnectionRecoveryV2Test', 'retainsMinimumScanButNeverExtendsShorterExistingWindow'),
    ('dezz.status.widget.phone.transport.v2.EnrolledConnectionRecoveryV2Test', 'morning395FreshAdvertisementAndFastFailureKeepLiveClientThenBoundNextScan'),
    ('dezz.status.widget.phone.transport.v2.EnrolledConnectionRecoveryV2Test', 'long133CountsOnlyRunningScanUntilReceiptAndOnlyOnce'),
    ('dezz.status.widget.phone.transport.v2.EnrolledConnectionRecoveryV2Test', 'failedOrUnavailableScannerAndOtherOperationCannotShortenScan'),
    ('dezz.status.widget.phone.transport.v2.EnrolledConnectionRecoveryV2Test', 'allowanceDoesNotSurviveSuccessEpochChangeOtherOwnerOrReenrollment'),
    ('dezz.status.widget.instrument.InstrumentWakeRecoveryTest', 'secondQueuedWithdrawalRequiresSignalsAfterTheLastExit'),
    ('dezz.status.widget.instrument.InstrumentWakeRecoveryTest', 'replayCannotInterruptCurrentProbeOrCrossDriveBoundary'),
    ('dezz.status.widget.instrument.InstrumentWakeRecoveryTest', 'morningExitAfterDrawAndSevenHostRequestsDoNotAuthorizeReclaim'),
    ('dezz.status.widget.instrument.InstrumentWakeRecoveryTest', 'idlePairDeliveredBeforeDelayedExitUsesBothBinderReceiptsOnce'),
    ('dezz.status.widget.launcher.MediaAutoResumeWifiTest', 'linkChangeRechecksConnectionWithoutSpendingTheFallbackPeriod'),
    ("dezz.status.widget.update.UpdateDnsHandoverTest",
     "retriesOnlyFailedMetadataHopAfterValidatedWifiWithinOriginalBudget"),
    ("dezz.status.widget.sprut.SprutCloudTransportTest",
     "repeatedEthernetFailuresBackOffWithoutPenalizingANewPath"),
    ("dezz.status.widget.RuntimeSnapshotPreferencesTest",
     "mediaStopDuringSlowCheckpointKeepsLatestAndNormalDeadline"),
    ("dezz.status.widget.RuntimeSnapshotPreferencesTest",
     "mediaAndTelemetryBackOffOnSlowDiskThenResume"),
    ("dezz.status.widget.hud.ManeuverCardMeasurementTest",
     "hiddenThenConsumesNeitherSpaceNorAnEmptyRowInAutomaticLayout"),
    ("dezz.status.widget.navigation.ManeuverAuxiliaryCaptionTest",
     "annotationsNumbersAndUnrelatedWordsArePreserved"),
    ("dezz.status.widget.navigation.ManeuverAuxiliaryCaptionTest",
     "lanesUseTheWholeRowAndAPrefixAloneReservesNoRow"),
    ("dezz.status.widget.navigation.ManeuverAuxiliaryCaptionTest",
     "bothDisplaysKeepTheNextArrowAndDistanceWithoutThen"),
    ("dezz.status.widget.instrument.InstrumentWakeRecoveryTest",
     "delayedReturnNeverOverridesDriverOrLaterPriorityBoundary"),
    ("dezz.status.widget.instrument.InstrumentWakeRecoveryTest",
     "queuedOemReturnAfterExitUsesReceiptTimeWithoutReusingTheOldFrame"),
    ('dezz.status.widget.instrument.InstrumentWakeRecoveryTest', 'firstDriveDuringPackageLaunchKeepsOnlyItsFreshReplyAndDraw'),
    ('dezz.status.widget.instrument.InstrumentWakeRecoveryTest', 'initialDriveBeforeQueuedLaunchRegistrationNeedsSameLiveRequest'),
    ('dezz.status.widget.instrument.InstrumentWakeRecoveryTest', 'firstDriveWillNotReuseCompletedStaleOrNonLaunchCommands'),
    ('dezz.status.widget.instrument.InstrumentWakeRecoveryTest', 'joinedLaunchKeepsOriginalDeadlineAndIsRevokedOnLossOfPriority'),
    ('dezz.status.widget.launcher.MediaAutoResumeWifiTest', 'callbackBurstIsOneShotAndTransientLossCanRearm'),
    ('dezz.status.widget.launcher.MediaAutoResumeWifiTest', 'duplicateDeliveryCannotSlideDeadlineOrSpendAttempt'),
    ('dezz.status.widget.launcher.MediaAutoResumeWifiTest', 'restartOrSupersedingBootCannotInheritPollSuppression'),
    ('dezz.status.widget.dim.DimMenuVendorBridgeTest', 'presentationFeedbackNormalizesIgnOffAndRespectsPriorities'),
    ('dezz.status.widget.dim.DimMenuVendorBridgeTest', 'navigationIsOptInAndInitialGrantAndWithdrawalKeepTheirOrder'),
    ('dezz.status.widget.dim.DimMenuVendorBridgeTest', 'navigationUsesIngressTimeAndRejectsReplacedOrStoppedCallbacks'),
    ('dezz.status.widget.dim.DimMenuVendorBridgeTest', 'missingOptionalNavigationOwnerDoesNotDisableMenu'),
    ('dezz.status.widget.dim.DimNavigationSubscriptionTest', 'oldCloseCannotEraseNewCallbackAndRetiredProxiesAreSilent'),
    ('dezz.status.widget.dim.DimNavigationSubscriptionTest', 'registrationThatFailsAfterAssigningSlotDoesNotLeaveListener'),
    ('dezz.status.widget.instrument.InstrumentPresentationTest', 'fieldTimingsAndBothOrdersOfFrameAndPermission'),
    ('dezz.status.widget.instrument.InstrumentPresentationTest', 'staleOrVeryLatePermissionCannotConfirmPresentation'),
    ('dezz.status.widget.instrument.InstrumentPresentationTest', 'delayedColdDrawIsValidOnlyForTheRightAttempt'),
    ('dezz.status.widget.instrument.InstrumentPresentationTest', 'failedLocalSendCannotBeCertifiedByModeOrFrame'),
    ('dezz.status.widget.instrument.InstrumentWakeRecoveryTest', 'dimOnAloneIsNotDriveAndDimOffCancels'),
    ('dezz.status.widget.instrument.InstrumentWakeRecoveryTest', 'dimReturnAndDriveCanArriveInEitherOrderOnceAfterOff'),
    ('dezz.status.widget.instrument.InstrumentWakeRecoveryTest', 'acceptedRequestAndTabDoNotMeanPermission'),
    ('dezz.status.widget.instrument.InstrumentWakeRecoveryTest', 'automaticHostCannotOvertakeOwnerProbeOrRepeatAfterLocalSend'),
    ('dezz.status.widget.instrument.InstrumentWakeRecoveryTest', 'normalLaunchWithReplyAndDrawDoesNotSpendWakeBudget'),
    ('dezz.status.widget.instrument.InstrumentWakeRecoveryTest', 'driverSelectionExitArAndDenialRevokeInFlightEvenAcrossLateReplies'),
    ('dezz.status.widget.instrument.InstrumentWakeRecoveryTest', 'oldPermissionDoesNotSkipWakeAndOffInvalidatesIt'),
    ('dezz.status.widget.phone.PhoneConnectorControllerContractTest', 'missingAgMethodStopsOnlySignalBackfill'),
    ('dezz.status.widget.phone.transport.v2.AncsConnectionAttemptV2Test', 'repeatedTimeoutScanEndsAtOriginalDeadlineWithoutShorteningFreshConnect'),
    ('dezz.status.widget.phone.transport.v2.AncsConnectionAttemptV2Test', 'lateScanAndReceiptCannotArmNewWindow'),
    ('dezz.status.widget.phone.transport.v2.EnrolledConnectionRecoveryV2Test', 'repeatedTimeoutsRequireFailedControlAndOrdinaryFollowUpForSameBinding'),
    ('dezz.status.widget.phone.transport.v2.EnrolledConnectionRecoveryV2Test', 'noConfirmedSingleCallTimeoutOrInterruptedSeriesKeepsOrdinaryRetry'),
    ('dezz.status.widget.phone.transport.v2.android.AncsBluetoothCaptureV2Test', 'newOwnerOrReassertDuringReadFencesPostCallbackPackets'),
    ('dezz.status.widget.phone.transport.v2.android.AncsBluetoothCaptureV2Test', 'invalidationDuringDumpDropsResultAndNoOtherStatusHasPostWindow'),
    ('dezz.status.widget.phone.transport.v2.android.AncsHciSummaryV2Test', 'delayedCancellationTracesEveryStepAcross133WithoutAttributingCause'),
    ('dezz.status.widget.phone.transport.v2.android.AncsHciSummaryV2Test', 'followOnlyAnAlreadyAcceptedRequestAndStopAtFiveHundredMillis'),
    ('dezz.status.widget.phone.transport.v2.android.AncsHciSummaryV2Test', 'newCreateOrForeignPeerCannotCompleteTheEarlierAttempt'),
    ('dezz.status.widget.phone.transport.v2.android.AncsHciSummaryV2Test', 'duplicateTerminalOrWrongCancelAckCannotReportCancellation'),
    ('dezz.status.widget.phone.transport.v2.android.AncsStackEvidenceV2Test', 'isolateSingleClientAmongSixWithoutAssigningTheGlobalTimer'),
    ('dezz.status.widget.phone.transport.v2.android.AncsStackEvidenceV2Test', 'duplicateOrConflictingRegistrationCannotBorrowAnotherClientsReason'),
    ('dezz.status.widget.phone.transport.v2.android.AncsStackEvidenceV2Test', 'dumpCountsOnlyNearDisconnectsAndDoesNotResolveDuplicates'),
    ('dezz.status.widget.sprut.SprutDnsRecoveryControllerTest', 'delayedDefaultChangeDuringStartupNeedsNoConnectivityCallback'),
    ('dezz.status.widget.sprut.SprutDnsRecoveryControllerTest', 'unchangedNetworkStartupWatchIsFiniteAndLeavesResolverAuthority'),
    ('dezz.status.widget.sprut.SprutDnsRecoveryControllerTest', 'pendingDnsRetryRequiresRealImprovementEvenWithDuplicateHints'),
    ('dezz.status.widget.sprut.SprutDnsRecoveryControllerTest', 'actualWifiReturnAdvancesFailedEthernetExactlyOnce'),
    ('dezz.status.widget.sprut.SprutDnsRecoveryControllerTest', 'pausedFailedDnsRetryCannotRestartEvenOnReadyRoute'),
    ('dezz.status.widget.sprut.SprutDnsRecoveryTest', 'failedValidatedEthernetDoesNotBecomeReadyFromItsOwnRepeatedHint'),
    ('dezz.status.widget.sprut.SprutDnsRecoveryTest', 'completedOldAnswerCannotCrossNetworkBeforeDeferredCheck'),
    ('dezz.status.widget.sprut.SprutDnsRecoveryTest', 'sameNetworkChangedServersCanRescueButReorderingCannot'),
    ('dezz.status.widget.sprut.SprutDnsRecoveryTest', 'missingWatchSchedulerDoesNotBreakSuccessfulResolution'),
    ('dezz.status.widget.diagnostics.MusicWaveRecoveryTest', 'validatedEthernetToWifiRequiresNewNativeCommit'),
    ('dezz.status.widget.diagnostics.MusicWaveRecoveryTest', 'sameRouteCanRegainValidationOrRemainUnavailable'),
    ('dezz.status.widget.diagnostics.MusicWaveRecoveryTest', 'noReaderNoNetworkAndRepeatedOfflineCannotRunForever'),
    ('dezz.status.widget.diagnostics.MusicWaveRecoveryTest', 'lateNetworkResponsesCannotMoveAnotherEpisode'),
    ('dezz.status.widget.diagnostics.MusicWaveRecoveryTest', 'staleFutureAndMissingSequencesCannotProveReturn'),
    ('dezz.status.widget.diagnostics.MusicWaveRecoveryTest', 'differentProcessUnknownModeAndClockConflictAreNotSuccess'),
    ('dezz.status.widget.diagnostics.MusicWaveRecoveryTest', 'nativeRetryFailureWithoutObservedOfflineRetainsItsRealTrigger'),
    ('dezz.status.widget.phone.transport.v2.AncsConnectionAttemptV2Test', 'replacementSilenceKeepsLate388SuccessOnSameWrapper'),
    ('dezz.status.widget.phone.transport.v2.AncsConnectionAttemptV2Test', 'queuedReceiptAndMissingRegistrationKeepTheOriginalWindow'),
    ('dezz.status.widget.phone.transport.v2.android.AncsBluetoothCaptureV2Test', 'silentAndDescriptorNeverConsumeConnectionBudget'),
    ('dezz.status.widget.phone.transport.v2.android.AncsBluetoothCaptureV2Test', 'descriptorStatusIsNotConnectionEvidence'),
    ('dezz.status.widget.phone.transport.v2.android.AncsBluetoothCaptureV2Test', 'silentCheckExcludesFutureCompletionAndUnrelatedClients'),
    ("dezz.status.widget.phone.transport.v2.android.AndroidCentralC5PriorityTest",
     "invalidParameterAfterRemovalPreservesOwnerAndDeliversNextNotification"),
    ("dezz.status.widget.phone.transport.v2.AncsConsumerCoreV2Test",
     "invalidParameterCancelsOnlyItsOwnDeadlineAndStartsNextRequest"),
    ("dezz.status.widget.shell.LocalAdbEndpointTest",
     "lastSuccessfulLocalInterfaceTakesPriorityOverSavedLoopback"),
    ("dezz.status.widget.backup.BackupDefaultsMigrationTest",
     "restores397AndOlderDefaultsOn398WithoutMutatingRejectedSnapshots"),
    ("dezz.status.widget.phone.transport.v2.android.AncsBluetoothCaptureV2Test",
     "actualAdbFramesGiveOnlyAllowlistedMetadata"),
    ("dezz.status.widget.phone.transport.v2.android.AncsBluetoothCaptureV2Test",
     "invalidationPreventsNextCommandAndDiscardsOldEvidence"),
    ("dezz.status.widget.phone.transport.v2.android.AncsHciSummaryV2Test",
     "cancelSequenceRequiresAllFiveEventsAndReturnsOnlyWhitelistedFields"),
    ("dezz.status.widget.phone.transport.v2.android.AncsStackEvidenceV2Test",
     "nearRowsFromBeforeThisWrapperAreNeverBorrowed"),
)
MIGRATION_CLASS = 'dezz.status.widget.backup.BackupDefaultsMigrationTest'
MIGRATION_CASE = 'restores399AndOlderDefaultsOn400WithoutMutatingRejectedSnapshots'


def sha(data):
    return hashlib.sha256(data).hexdigest()


def recount(root, migration_case):
    paths = sorted(root.rglob('TEST-*.xml'))
    if not paths:
        raise ValueError('No Android XML reports')
    aggregate = Counter({key: 0 for key in COUNTERS})
    nodes = Counter({key: 0 for key in COUNTERS})
    identities = Counter()
    class_counts = Counter()
    manifest = {}
    mismatches = []
    special_cases = []
    total_seconds = 0.0
    for path in paths:
        if path.is_symlink() or path.stat().st_size > 32 * 1024 * 1024:
            raise ValueError('Unexpected report file type/size: ' + path.name)
        data = path.read_bytes()
        if b'<!DOCTYPE' in data or b'<!ENTITY' in data:
            raise ValueError('DTD/entity declaration is not allowed')
        if path.name in manifest:
            raise ValueError('Duplicate report filename: ' + path.name)
        manifest[path.name] = {'sha256': sha(data), 'size': len(data)}
        suite = ET.fromstring(data)
        if suite.tag != 'testsuite':
            raise ValueError('Unexpected report root: ' + suite.tag)
        declared = {key: int(suite.attrib.get(key, '0')) for key in COUNTERS}
        if any(value < 0 for value in declared.values()):
            raise ValueError('Negative suite count')
        found = Counter({key: 0 for key in COUNTERS})
        for case in suite.findall('./testcase'):
            identity = (case.attrib.get('classname', ''), case.attrib.get('name', ''))
            if not all(identity):
                raise ValueError('Missing classname/name')
            identities[identity] += 1
            class_counts[identity[0]] += 1
            found['tests'] += 1
            for plural, child in [('failures', 'failure'), ('errors', 'error'), ('skipped', 'skipped')]:
                children = case.findall('./' + child)
                if len(children) > 1:
                    raise ValueError('Repeated result node in one testcase')
                found[plural] += len(children)
            if identity[0] == MIGRATION_CLASS and (
                    identity[1] == migration_case or identity[1].startswith(migration_case + '[')):
                special_cases.append({'class': identity[0], 'name': identity[1],
                                      'passed': not any(case.findall('./' + kind)
                                                        for kind in ('failure', 'error', 'skipped'))})
        if declared != dict(found):
            mismatches.append({'file': path.name, 'attributes': declared, 'nodes': dict(found)})
        aggregate.update(declared)
        nodes.update(found)
        total_seconds += float(suite.attrib.get('time', '0'))
    names = {(cls, method.split('[', 1)[0]) for cls, method in identities}
    missing = set(REQUIRED_ANDROID_TESTS) - names
    if missing:
        raise ValueError(f'Missing required Android regression cases: {sorted(missing)}')
    duplicates = [{'class': key[0], 'name': key[1], 'count': count}
                  for key, count in sorted(identities.items()) if count > 1]
    return {'suite_count': len(paths), 'suite_attributes': dict(aggregate),
            'testcase_nodes': dict(nodes), 'unique_case_identities': len(identities),
            'duplicate_case_identities': duplicates, 'per_suite_mismatches': mismatches,
            'suite_seconds_sum': round(total_seconds, 6), 'files': manifest,
            'verified_case_ids': [f'{cls}.{method}' for cls, method in REQUIRED_ANDROID_TESTS],
            'critical_class_case_counts': {name: class_counts[name] for name in (
                MIGRATION_CLASS, 'dezz.status.widget.update.NatroSelfUpdateIntentTest',
                'dezz.status.widget.update.UpdateActivityFlowTest',
                'dezz.status.widget.update.NatroUpdaterAndroid9Test')},
            'required_migration_case': migration_case, 'migration_cases': special_cases}


def verify_identity(metadata, label, wanted):
    for key, expected in wanted.items():
        if str(metadata.get(key)) != expected:
            raise ValueError(label + ' identity mismatch: ' + key)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--candidate', required=True, type=Path)
    parser.add_argument('--test-reports', required=True, type=Path)
    parser.add_argument('--output', required=True, type=Path)
    for name in ('source', 'tree', 'orchestrator'):
        parser.add_argument('--' + name, required=True)
    parser.add_argument('--run', required=True, type=int)
    parser.add_argument('--version', default='4.0.0')
    parser.add_argument('--version-code', default=208021433, type=int)
    parser.add_argument('--migration-case', default=MIGRATION_CASE)
    args = parser.parse_args()
    if not all(re.fullmatch('[0-9a-f]{40}', value) for value in
               (args.source, args.tree, args.orchestrator)) or args.run <= 0:
        parser.error('Full source/tree/orchestrator SHAs and a positive run ID are required')
    wanted = {'sourceCommit': args.source, 'sourceTree': args.tree,
              'orchestratorCommit': args.orchestrator, 'ciRunId': str(args.run)}
    result = {'pass': False, **wanted,
              'expectedVersionName': args.version, 'expectedVersionCode': args.version_code,
              'requiredMigrationCase': args.migration_case,
              'review_kind': 'Independent recount of existing artifacts; no tests rerun',
              'script': 'recount_ci_tests.py',
              'script_sha256': sha(Path(__file__).read_bytes())}
    try:
        candidate = recount(args.candidate / 'test-results', args.migration_case)
        retained = recount(args.test_reports, args.migration_case)
        result['android'] = candidate
        result['retained_android'] = {key: value for key, value in retained.items() if key != 'files'}
        result['copies_byte_identical'] = candidate['files'] == retained['files']
        for report in (candidate, retained):
            if report['per_suite_mismatches'] or report['duplicate_case_identities']:
                raise ValueError('XML count mismatch or duplicate testcase identity')
            if any(report['testcase_nodes'][key] for key in COUNTERS if key != 'tests'):
                raise ValueError('Nonpassing Android testcase')
            if not report['migration_cases'] or not all(x['passed'] for x in report['migration_cases']):
                raise ValueError('Actual Android required migration testcase missing/nonpassing')
        if not result['copies_byte_identical']:
            raise ValueError('Candidate and retained Android reports differ')
        manifest_path = args.candidate / 'candidate.json'
        manifest = json.loads(manifest_path.read_text())
        verify_identity(manifest, 'candidate', wanted)
        if (manifest.get('versionName'), manifest.get('versionCode')) != (args.version, args.version_code):
            raise ValueError('Candidate release version mismatch')
        if manifest.get('unitTests') != candidate['suite_attributes']:
            raise ValueError('Candidate unitTests differ from independent recount')
        python_path = args.candidate / 'python-test-result.json'
        python_result = json.loads(python_path.read_text())
        verify_identity(python_result, 'python', wanted)
        if (any(type(python_result.get(key)) is not int for key in COUNTERS)
                or python_result['tests'] <= 0
                or any(python_result.get(key) != 0 for key in ('failures', 'errors', 'skipped'))):
            raise ValueError('Python report missing counts or nonpassing')
        passed = python_result.get('passedTestIds')
        if (not isinstance(passed, list) or not all(isinstance(item, str) for item in passed)
                or len(set(passed)) != len(passed) or len(passed) != python_result['tests']
                or not set(REQUIRED_REGRESSION_TESTS).issubset(passed)):
            raise ValueError('Missing navigation or ANCS regression or incomplete Python test identities')
        # Host/JNI checks are separate from the Python and Android test totals.
        host = ['renewal/test.sh', 'renewal/portal/test.sh']
        host += ['renewal/smoke/' + name + '.py' for name in
                 ('pairing', 'marks', 'signatures', 'transaction', 'run')]
        host.append('renewal/check_native.py')
        apk = args.candidate / ('Natro-' + args.version + '-unsigned.apk')
        if sha(apk.read_bytes()) != manifest.get('unsignedSha256'):
            raise ValueError('CI Natro APK hash differs from candidate')
        payload = {}
        with ZipFile(apk) as package:
            files = package.namelist()
            for name in ('lib/arm64-v8a/librenewal.so', 'lib/arm64-v8a/libnatroportal.so',
                         'assets/renewal/credits.txt'):
                if files.count(name) != 1 or not package.getinfo(name).file_size:
                    raise ValueError('Missing or duplicate renewal payload: ' + name)
                payload[name] = sha(package.read(name))
        if python_result.get('renewal') != dict(passedChecks=host, payloadSha256=payload,
                androidNdk='27.3.13750724', rustVersion='1.96.0',
                rustTarget='aarch64-linux-android', androidApi=28):
            raise ValueError('Renewal check evidence differs from extracted APK or toolchain')
        result['renewal_payload_recounted'] = True
        result['python'] = python_result
        result['candidate_json_sha256'] = sha(manifest_path.read_bytes())
        result['python_report_sha256'] = sha(python_path.read_bytes())
        result['pass'] = True
    except Exception as failure:
        result['error'] = str(failure)
    result['limits'] = [
        'Android counts are independently recounted XML testcase nodes; Python is verified CI summary metadata.',
        'Repeated artifact copies and focused/local tests are not additive to full CI counts.',
        'This report does not certify signed APKs, native Android installer behavior or KX11 FIELD.'
    ]
    args.output.write_text(json.dumps(result, ensure_ascii=False, indent=2) + '\n')
    print(json.dumps({key: result.get(key) for key in ('pass', 'ciRunId', 'copies_byte_identical', 'error')}))
    return 0 if result['pass'] else 1


if __name__ == '__main__':
    raise SystemExit(main())
