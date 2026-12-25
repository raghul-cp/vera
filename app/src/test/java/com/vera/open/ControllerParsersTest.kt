package com.vera.open

import com.vera.open.data.controller.HomeAssistantController
import com.vera.open.data.controller.VeraLuupController
import com.vera.open.data.model.DeviceType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ControllerParsersTest {

    @Test
    fun parsesVeraLuupSdataJson() {
        val sample = """
            {
              "rooms": [
                {"id": 1, "name": "Showroom"},
                {"id": 2, "name": "Entrance"}
              ],
              "devices": [
                {"id": 10, "name": "Main Dimmer", "room": 1, "category": 2, "status": "1", "level": "65", "watts": "32"},
                {"id": 11, "name": "Front Deadbolt", "room": 2, "category": 7, "locked": "1", "batterylevel": "87"},
                {"id": 12, "name": "Store Thermostat", "room": 1, "category": 5, "temperature": "26.5", "heatsp": "22.0"}
              ]
            }
        """.trimIndent()

        val devices = VeraLuupController.parseSdata(sample)
        assertEquals(3, devices.size)

        val light = devices[0]
        assertEquals("vera_10", light.id)
        assertEquals("Showroom", light.room)
        assertEquals(DeviceType.LIGHT, light.type)
        assertTrue(light.isOn)
        assertEquals(65, light.brightness)
        assertEquals(32, light.powerWatts)

        val lock = devices[1]
        assertEquals(DeviceType.LOCK, lock.type)
        assertTrue(lock.isLocked)
        assertEquals(87, lock.batteryPct)

        val ac = devices[2]
        assertEquals(DeviceType.THERMOSTAT, ac.type)
        assertEquals(26.5f, ac.currentTemp, 0.01f)
        assertEquals(22.0f, ac.targetTemp, 0.01f)
    }

    @Test
    fun parsesHomeAssistantStatesJson() {
        val sample = """
            [
              {"entity_id": "light.showroom", "state": "on", "attributes": {"friendly_name": "Showroom Ceiling", "brightness": 128}},
              {"entity_id": "lock.front_door", "state": "unlocked", "attributes": {"friendly_name": "Front Door", "battery_level": 76}},
              {"entity_id": "climate.office", "state": "cool", "attributes": {"friendly_name": "Office AC", "current_temperature": 25.0, "temperature": 21.0}},
              {"entity_id": "person.owner", "state": "home", "attributes": {"friendly_name": "Owner"}}
            ]
        """.trimIndent()

        val devices = HomeAssistantController.parseStates(sample)
        assertEquals(3, devices.size)
        assertEquals(DeviceType.LIGHT, devices[0].type)
        assertEquals(50, devices[0].brightness)
        assertFalse(devices[1].isLocked)
        assertEquals(21.0f, devices[2].targetTemp, 0.01f)
    }
}
