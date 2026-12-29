package org.kurodev.dotnote.update

import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class PlayUpdateTest {
    @Test
    fun `a newer version on Play is available`() {
        assertEquals(PlayUpdate.Available, playUpdateOf(InstallStatus.UNKNOWN, UpdateAvailability.UPDATE_AVAILABLE, true))
    }

    @Test
    fun `an update that cannot download in the background is not offered`() {
        assertEquals(PlayUpdate.UpToDate, playUpdateOf(InstallStatus.UNKNOWN, UpdateAvailability.UPDATE_AVAILABLE, false))
    }

    @Test
    fun `no newer version means up to date`() {
        assertEquals(PlayUpdate.UpToDate, playUpdateOf(InstallStatus.UNKNOWN, UpdateAvailability.UPDATE_NOT_AVAILABLE, true))
    }

    @Test
    fun `an update downloaded before the app was closed is ready on the next start`() {
        val inProgress = UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS
        assertEquals(PlayUpdate.Ready, playUpdateOf(InstallStatus.DOWNLOADED, inProgress, true))
        assertEquals(PlayUpdate.Ready, playUpdateOf(InstallStatus.DOWNLOADED, UpdateAvailability.UPDATE_AVAILABLE, true))
    }

    @Test
    fun `a running download is not offered again`() {
        for (status in listOf(InstallStatus.PENDING, InstallStatus.DOWNLOADING)) {
            assertEquals(PlayUpdate.Downloading, playUpdateOf(status, UpdateAvailability.UPDATE_AVAILABLE, true))
        }
    }

    @Test
    fun `a failed or cancelled download is offered again`() {
        for (status in listOf(InstallStatus.FAILED, InstallStatus.CANCELED)) {
            assertEquals(PlayUpdate.Available, playUpdateOf(status, UpdateAvailability.UPDATE_AVAILABLE, true))
        }
    }
}
