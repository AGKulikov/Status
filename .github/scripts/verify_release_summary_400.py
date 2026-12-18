"""Bind the public 4.0.0 summary to the already verified release and CI evidence."""
import argparse
import hashlib
import json
from zipfile import ZipFile
from pathlib import Path
import xml.etree.ElementTree as ET

COUNTS = ("tests", "failures", "errors", "skipped")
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
CERT = "6e9855aedc008bbdd8a7fbf3f490be07f964b7ac658a837a1592647a08365c75"
PAIR_CHECKS = ("natroContractFields", "natroCapabilityGate", "natroMessageSend",
               "natroGeometryKeys", "natroPublicationPath", "natroDrawCollectors",
               "navigatorContractFields", "navigatorCapabilityAdvertisement",
               "navigatorMessageDispatch", "navigatorGeometryApply", "navigatorCoordinatorReserve")


def require(condition, message):
    if not condition:
        raise ValueError(message)


def read(path):
    return json.loads(path.read_text(encoding="utf-8"))


RENEWAL_CHECKS = [
    "renewal/test.sh", "renewal/portal/test.sh", "renewal/smoke/pairing.py",
    "renewal/smoke/marks.py", "renewal/smoke/signatures.py", "renewal/smoke/transaction.py",
    "renewal/smoke/run.py", "renewal/check_native.py",
]
RENEWAL_FILES = ("lib/arm64-v8a/librenewal.so", "lib/arm64-v8a/libnatroportal.so",
                 "assets/renewal/credits.txt")


def renewal_evidence(apk, checks):
    require(checks == RENEWAL_CHECKS, "Missing renewal checks")
    hashes = {}
    with ZipFile(apk) as archive:
        names = archive.namelist()
        for name in RENEWAL_FILES:
            require(names.count(name) == 1 and archive.getinfo(name).file_size > 0,
                    "Missing, empty or repeated renewal payload: " + name)
            hashes[name] = hashlib.sha256(archive.read(name)).hexdigest()
    return dict(passedChecks=checks, payloadSha256=hashes, androidNdk="27.3.13750724",
                rustVersion="1.96.0", rustTarget="aarch64-linux-android", androidApi=28)


def expected_summary(candidate_dir, release_dir, source, tree, orchestrator, run):
    candidate = read(candidate_dir / "candidate.json")
    natro = read(release_dir / "release-report.json")
    navigator = read(release_dir / "navigator-release-report.json")
    provenance = dict(sourceCommit=source, sourceTree=tree, ciRunId=str(run))
    for record in (candidate, natro, navigator):
        require(all(record.get(key) == value for key, value in provenance.items()), "Wrong summary source/run")
    require(candidate.get("orchestratorCommit") == natro.get("orchestratorCommit") == orchestrator,
            "Wrong build orchestration")
    android = dict.fromkeys(COUNTS, 0)
    suites = {}
    passed_android = set()
    for path in (candidate_dir / "test-results").glob("TEST-*.xml"):
        suite = ET.parse(path).getroot()
        for case in suite.findall("testcase"):
            if not any(case.find(name) is not None for name in ("error", "failure", "skipped")):
                passed_android.add((case.get("classname"), case.get("name", "").split("[", 1)[0]))
        counts = {key: int(suite.attrib.get(key, 0)) for key in COUNTS}
        require(suite.attrib["name"] not in suites, "Duplicate test suite")
        suites[suite.attrib["name"]] = counts
        for key in COUNTS:
            android[key] += counts[key]
    require(set(REQUIRED_ANDROID_TESTS).issubset(passed_android),
            "Missing required Android regression evidence")
    require(android == candidate["unitTests"] == natro["unitTests"] and android["tests"] > 0
            and not any(android[key] for key in COUNTS[1:]), "Wrong Android test evidence")
    python_path = candidate_dir / "python-test-result.json"
    python = read(python_path)
    require(all(python.get(key) == value for key, value in provenance.items())
            and python.get("orchestratorCommit") == orchestrator, "Wrong Python provenance")
    renewal = python.get("renewal")
    require(isinstance(renewal, dict), "Missing renewal evidence")
    for apk in (candidate_dir / "Natro-4.0.0-unsigned.apk", release_dir / "Natro-4.0.0-signed.apk"):
        require(renewal == renewal_evidence(apk, renewal.get("passedChecks")),
                "Renewal evidence does not match packaged files")
    python_counts = {key: python[key] for key in COUNTS}
    require(all(type(value) is int and value >= 0 for value in python_counts.values())
            and python_counts["tests"] > 0 and not any(python_counts[key] for key in COUNTS[1:]),
            "Python tests did not all pass")
    passed = python.get("passedTestIds")
    require(isinstance(passed, list) and all(isinstance(item, str) for item in passed)
            and len(set(passed)) == len(passed) == python_counts["tests"]
            and set(REQUIRED_REGRESSION_TESTS).issubset(passed),
            "Missing navigation or ANCS regression or incomplete Python test identities")
    require((natro["versionName"], natro["versionCode"], natro["signedApk"]) ==
            ("4.0.0", 208021433, "Natro-4.0.0-signed.apk"), "Wrong Natro version")
    require((navigator["versionName"], navigator["versionCode"], navigator["apk"]) ==
            ("30.3.0 Natro 4.0.0", 739564677, "Navigator-30.3.0-Natro-4.0.0-signed.apk"),
            "Wrong Navigator version")
    require(natro["certificateSha256"] == navigator["certificateSha256"] == CERT, "Wrong stable signer")
    require(natro["previous"]["versionName"] == "3.9.9"
            and navigator["previousVersionName"] == "30.3.0 Natro 3.9.9", "Wrong install-over target")
    require(natro["previous"]["versionCode"] == 208021432
            and natro["previous"]["sha256"] == "ce57ef7c4fe77e0a0f54c80f0ac4991bc2b0d21049c3d2e5f96c61b03e2bf4f0"
            and navigator["previousVersionCode"] == 739564676
            and navigator["previousSha256"] == "8016e3d335c065e02971cfca9c4885ac5d0382f68e5c698e1815bc65430c10c9",
            "Wrong pinned previous APKs")
    require(candidate.get("helperChanged") is False and natro.get("helperChanged") is False
            and candidate.get("standalone") is True, "Wrong release composition")
    required_pair = dict(pairRequired=True, versionName="30.3.0 Natro 4.0.0", versionCode=739564677)
    require(candidate.get("navigator") == natro.get("navigator") == required_pair
            and natro.get("navigatorPairRequired") is True, "Missing explicit required Navigator pair")
    require(natro.get("physicalKx11Verification") == navigator.get("physicalKx11Verification") == "pending",
            "Physical verification cannot be inferred from CI")
    for report in (natro, navigator):
        require(all(report.get(key) is True for key in
                    ("signatureV2", "signatureV3", "zipalign16KiB", "installOverMetadataVerified")),
                "Missing signature, alignment or install-over evidence")
    require(natro.get("signerCount") == 1 and navigator.get("exactApi28") is True,
            "Missing single-signer/API28 evidence")
    pair_proofs = []
    for directory, natro_sha, navigator_sha in (
            (candidate_dir, candidate.get("unsignedSha256"), navigator.get("unsignedSha256")),
            (release_dir, natro["signedSha256"], navigator["sha256"])):
        path = directory / "map-protected-pair-verification.json"
        pair = read(path)
        require(pair.get("schema") == 1 and pair.get("capabilityBit") == 17
                and pair.get("capabilityValue") == 131072 and pair.get("message") == 23,
                "Wrong protected-area IPC version")
        require(natro_sha and navigator_sha and pair.get("natroSha256") == natro_sha
                and pair.get("navigatorSha256") == navigator_sha, "Wrong protected-area APK pair")
        require(all(pair.get("checks", {}).get(key) is True for key in PAIR_CHECKS)
                and isinstance(pair.get("verifiedPaths"), list) and pair["verifiedPaths"]
                and pair.get("physicalKx11Verification") == "pending", "Incomplete actual DEX pair evidence")
        pair_proofs.append((pair, hashlib.sha256(path.read_bytes()).hexdigest()))
    require(pair_proofs[0][0]["verifiedPaths"] == pair_proofs[1][0]["verifiedPaths"],
            "Protected-area call paths differ after signing")
    result = dict(sourceCommit=source, sourceTree=tree, orchestratorCommit=orchestrator,
                  buildRunId=int(run), buildRunUrl=f"https://github.com/AGKulikov/Status/actions/runs/{run}",
                  androidTests=android, pythonTests=python_counts,
                  pythonEvidenceSha256=hashlib.sha256(python_path.read_bytes()).hexdigest(),
                  releaseApks=[natro["signedApk"], navigator["apk"]],
                  natroSignedSha256=natro["signedSha256"], navigatorSignedSha256=navigator["sha256"],
                  stableSigner=CERT, renewal=renewal, helperChanged=False, navigatorChanged=True,
                  releaseComposition="Natro and Navigator", navigatorPairRequired=True,
                  requiredNavigatorVersion="30.3.0 Natro 4.0.0", musicVersion=8, musicChanged=False, natroBuildStagedIndependently=True,
                  installOverNatroVersion="3.9.9", installOverNavigatorVersion="30.3.0 Natro 3.9.9",
                  protectedAreasIpc=dict(capabilityBit=17, capabilityValue=131072, message=23,
                      actualDexPairVerified=True, unsignedEvidenceSha256=pair_proofs[0][1],
                      signedEvidenceSha256=pair_proofs[1][1]),
                  physicalKx11Verification="pending")
    return result, suites


def verify_summary(summary, expected, suites):
    for key, value in expected.items():
        require(summary.get(key) == value, "Verification summary mismatch: " + key)
    seen = set()
    for item in summary.get("regressionSuites", []):
        name = item["name"]
        require(name not in seen and name in suites and
                {key: item[key] for key in COUNTS} == suites[name], "Wrong regression suite: " + name)
        seen.add(name)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    for key in ("candidate", "release", "summary"):
        parser.add_argument("--" + key, required=True, type=Path)
    for key in ("source", "tree", "orchestrator", "run"):
        parser.add_argument("--" + key, required=True)
    parser.add_argument("--write", action="store_true", help="Create a new summary from actual evidence")
    args = parser.parse_args()
    expected, suites = expected_summary(args.candidate, args.release, args.source, args.tree,
                                       args.orchestrator, args.run)
    if args.write:
        with args.summary.open("x", encoding="utf-8") as stream:
            stream.write(json.dumps(expected, indent=2) + "\n")
    verify_summary(read(args.summary), expected, suites)
    print("Release summary matches verified CI and APK reports")


if __name__ == "__main__":
    main()
