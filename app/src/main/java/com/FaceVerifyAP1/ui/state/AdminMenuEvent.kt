package com.FaceVerifyAP1.ui.state

sealed interface AdminMenuEvent {
    data object OpenUserManager : AdminMenuEvent
    data object OpenAccessControl : AdminMenuEvent
    data object OpenAttendance : AdminMenuEvent
    data object OpenCommunication : AdminMenuEvent
    data object OpenSystemSettings : AdminMenuEvent
    data object OpenSystemInfo : AdminMenuEvent
    data object OpenDataManage : AdminMenuEvent
    data object OpenExportRecords : AdminMenuEvent
}
