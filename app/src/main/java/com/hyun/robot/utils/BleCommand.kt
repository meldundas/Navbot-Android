package com.hyun.robot.utils

import org.json.JSONObject
import java.nio.charset.StandardCharsets


class BleCommand {
    companion object {
        const val BASE_HEIGHT = 0x20.toByte()
        private const val HEADER_1 = 0x55.toByte()
        private const val HEADER_2 = 0xAA.toByte()
        const val EMPTY_BYTE = 0x00.toByte()
        const val BYTE_01 = 0x01.toByte()
        private const val MODE = BYTE_01
        private const val STABLE_OFF = EMPTY_BYTE
        private const val STABLE_ON = BYTE_01
        private const val CMD_MANEUVER = 0x00.toByte()
        private const val CMD_WIFI = 0x01.toByte()
        private const val CMD_JSON = 0x02.toByte()
        private const val ClOUD_TOKEN ="cloud_token"
        private const val OPENAI_TOKEN ="openai_token"

        @JvmStatic
        fun getOpenAIToken(): String{
            return OPENAI_TOKEN
        }

        @JvmStatic
        fun getCloudToken(): String{
            return ClOUD_TOKEN
        }

        @JvmStatic
        fun intToUnsignedByte(value: Int): Byte {
            return (value and 0xFF).toByte()
        }

        @JvmStatic
        fun getBleCommand(
            roll: Byte = EMPTY_BYTE,
            height: Byte = EMPTY_BYTE,
            linearH: Byte = EMPTY_BYTE,
            linearW: Byte = EMPTY_BYTE,
            angular: Byte = EMPTY_BYTE,
            stable: Byte = STABLE_ON,
            dir: Byte = EMPTY_BYTE,
            joyY: Byte = EMPTY_BYTE,
            joyX: Byte = EMPTY_BYTE
        ): ByteArray {
            return byteArrayOf(
                HEADER_1, // 55
                HEADER_2, //AA
                CMD_MANEUVER,
                EMPTY_BYTE,
                EMPTY_BYTE,
                roll,//Rolling Angle, value range -30 to 30.
                height,//The height of the robot, with a value range of 32 to 85.
                EMPTY_BYTE,//Linear speed, with a value range of -200 to 200.
                linearW,//Linear speed, with a value range of -200 to 200.
                angular,//The angular velocity of the robot, with a value range of -100 to 100
                stable,//The stable state of the robot: 1 on, 0 off
                MODE,
                dir,//The movement direction of the robot is defaulted to 0, jump:1
                joyY,//The Y-axis data of the joystick, with a value range of -100 to 100.
                joyX,//The X-axis data of the joystick, with a value range of -100 to 100.
                EMPTY_BYTE,
                EMPTY_BYTE,
                EMPTY_BYTE,
                EMPTY_BYTE,
                EMPTY_BYTE
            )
        }

        @JvmStatic
        fun getES02BleCommand(
            CH1_roll: Byte = EMPTY_BYTE,
            CH2_height: Byte = EMPTY_BYTE,
            CH3_pitching: Byte = EMPTY_BYTE,
            Ch4_yaw: Byte = EMPTY_BYTE,
            SWA_en: Byte = EMPTY_BYTE,
            SWB_posture: Byte = STABLE_ON,
            SWC_roll_mode: Byte = EMPTY_BYTE,
            SWD_posture_option:Byte = EMPTY_BYTE,
            joyY: Byte = EMPTY_BYTE,
            joyX: Byte = EMPTY_BYTE
        ): ByteArray {
            return byteArrayOf(
                HEADER_1, // 55
                HEADER_2, //AA
                CMD_MANEUVER,
                EMPTY_BYTE,
                EMPTY_BYTE,
                CH1_roll,//The robot leans to the left and right. Value 100 to -100.
                CH2_height,//The height of the robot. Value 0 to 100
                CH3_pitching,//Move forward or backward. Value 100 to -100.
                Ch4_yaw,//The robot spin. Value 100 to -100.
                SWA_en,//3-section switch, 0:stop, 1:start, 2:start and touch tablet enable
                SWB_posture,//2-section switch, 0:posture mode, 1:mark mode.
                SWC_roll_mode,//2-section switch, manual or auto roll, 0:manual , 1:auto .
                SWD_posture_option,//3-section switch, 0:default, 1:pitching adjust, 2:ball poise
                joyY,//The Y-axis data of the joystick, with a value range of -100 to 100.
                joyX,//The X-axis data of the joystick, with a value range of -100 to 100.
                EMPTY_BYTE,
                EMPTY_BYTE,
                EMPTY_BYTE,
                EMPTY_BYTE,
                EMPTY_BYTE
            )
        }



        @JvmStatic
        fun getWifiBleCommand(ssid:String,password:String ): ByteArray {
            val ssidArr = hexStringToByteArray(ssid)
            val passwordArr = hexStringToByteArray(password)
            val header = byteArrayOf(
                HEADER_1, // 55
                HEADER_2, //AA
                CMD_WIFI,   // BYTE_01
                EMPTY_BYTE,   // EMPTY_BYTE
                EMPTY_BYTE    // EMPTY_BYTE
            )
            return header + ssidArr + passwordArr
        }

        private fun hexStringToByteArray(hex: String): ByteArray {
            val bytes = ByteArray(hex.length / 2)
            for (i in bytes.indices) {
                bytes[i] = hex.substring(i * 2, i * 2 + 2).toInt(16).toByte()
            }
            return bytes
        }

        @JvmStatic
        fun getWifiBleCommandArrayList(ssid:String,password:String): List<ByteArray> {
            return splitWithPacketNum(getWifiBleCommand(ssid,password), byteArrayOf(HEADER_1, HEADER_2, CMD_WIFI))
        }

        private fun splitInto20ByteArrays(command: ByteArray, prefix: ByteArray = byteArrayOf(HEADER_1, HEADER_2, CMD_WIFI, EMPTY_BYTE, EMPTY_BYTE)): List<ByteArray> {
            val result = mutableListOf<ByteArray>()
            for (i in command.indices step 15) {
                val endIndex = minOf(i + 15, command.size)
                val chunk = command.copyOfRange(i, endIndex)
                val paddedChunk = ByteArray(20)
                System.arraycopy(prefix, 0, paddedChunk, 0, prefix.size)
                System.arraycopy(chunk, 0, paddedChunk, prefix.size, chunk.size)
                result.add(paddedChunk)
            }
            return result
        }

        @JvmStatic
        fun getDeviceInfoCommand(): List<ByteArray> {
            val jsonObject = JSONObject("""{"type":"get_device_info"}""")
            val byteArray = jsonObject.toString().toByteArray(StandardCharsets.UTF_8)
            return getJsonBleCommandArrayList(byteArray)
        }

        @JvmStatic
        fun sysWebSocketServerCommand(host:String,url:String,port:Int): List<ByteArray> {
            val jsonObject =JSONObject("""{"type":"sys_web_socket_server","host":"$host","path":"$url","port":${port}}""")
            val byteArray = jsonObject.toString().toByteArray(StandardCharsets.UTF_8)
            return getJsonBleCommandArrayList(byteArray)
        }

        @JvmStatic
        fun sysRestartCommand(): List<ByteArray> {
            val jsonObject = JSONObject("""{"type":"sys_restart"}""")
            val byteArray = jsonObject.toString().toByteArray(StandardCharsets.UTF_8)
            return getJsonBleCommandArrayList(byteArray)
        }

        @JvmStatic
        fun offServoCommand(): List<ByteArray> {
            val jsonObject = JSONObject("""{"type":"off_servo"}""")
            val byteArray = jsonObject.toString().toByteArray(StandardCharsets.UTF_8)
            return getJsonBleCommandArrayList(byteArray)
        }

        @JvmStatic
        fun onServoCommand(): List<ByteArray> {
            val jsonObject = JSONObject("""{"type":"on_servo"}""")
            val byteArray = jsonObject.toString().toByteArray(StandardCharsets.UTF_8)
            return getJsonBleCommandArrayList(byteArray)
        }

        @JvmStatic
        fun calibrateServoCommand(): List<ByteArray> {
            val jsonObject = JSONObject("""{"type":"calibrate_servo"}""")
            val byteArray = jsonObject.toString().toByteArray(StandardCharsets.UTF_8)
            return getJsonBleCommandArrayList(byteArray)
        }

        @JvmStatic
        fun setNameCommand(name:String): List<ByteArray> {
            val jsonObject = JSONObject("""{"type":"set_name","name":"$name"}""")
            val byteArray = jsonObject.toString().toByteArray(StandardCharsets.UTF_8)
            return getJsonBleCommandArrayList(byteArray)
        }

        @JvmStatic
        fun sysWifiCommand(ssid:String,password:String,state:String): List<ByteArray> {
            // “state” =  “client”; or ”close”;
            val jsonObject = JSONObject("""{"type":"sys_wifi","ssid":"$ssid","password":"$password","state":"$state"}""")
            val byteArray = jsonObject.toString().toByteArray(StandardCharsets.UTF_8)
            return getJsonBleCommandArrayList(byteArray)
        }

        @JvmStatic
        fun setCloudToken(token:String): List<ByteArray> {
            val jsonObject = JSONObject("""{"type":"set_cloud_token","token":"$token"}""")
            val byteArray = jsonObject.toString().toByteArray(StandardCharsets.UTF_8)
            return getJsonBleCommandArrayList(byteArray)
        }

        @JvmStatic
        fun setOpenaiToken(token:String,): List<ByteArray> {
            val jsonObject = JSONObject("""{"type":"set_openai_token","token":"$token"}""")

            val byteArray = jsonObject.toString().toByteArray(StandardCharsets.UTF_8)
            return getJsonBleCommandArrayList(byteArray)
        }

        @JvmStatic
        fun showExpression(file:String,time:Int): List<ByteArray> {
            val jsonObject = JSONObject("""{"type":"show_expression","file":"$file","time":$time}""")
            val byteArray = jsonObject.toString().toByteArray(StandardCharsets.UTF_8)
            return getJsonBleCommandArrayList(byteArray)
        }

        @JvmStatic
        fun getExpression(): List<ByteArray>{
            val jsonObject = JSONObject("""{"type":"get_expression"}""")
            val byteArray = jsonObject.toString().toByteArray(StandardCharsets.UTF_8)
            return getJsonBleCommandArrayList(byteArray)
        }

        @JvmStatic
        fun getJsonBleCommand(command: ByteArray): ByteArray {
            val baseJsonArray = byteArrayOf(
                HEADER_1, // 55
                HEADER_2, //AA
                CMD_JSON,
                EMPTY_BYTE,
                EMPTY_BYTE,
            )
            val result = ByteArray(20)
            System.arraycopy(baseJsonArray, 0, result, 0, baseJsonArray.size)
            System.arraycopy(command, 0, result, baseJsonArray.size, command.size)
            return result
        }

        @JvmStatic
        fun getJsonBleCommandArrayList(command: ByteArray): List<ByteArray> {
            val baseJsonArray = byteArrayOf(
                HEADER_1, // 55
                HEADER_2, //AA
                CMD_JSON,
                EMPTY_BYTE,
                EMPTY_BYTE,
            )
            return splitWithPacketNum(command,baseJsonArray)
        }



        private fun splitWithPacketNum(command: ByteArray,prefix: ByteArray = byteArrayOf(HEADER_1, HEADER_2, EMPTY_BYTE)): List<ByteArray> {
            val result = mutableListOf<ByteArray>()
            val totalPackets = (command.size + 14) / 15

            for (i in 0 until totalPackets) {
                val packetNum = (totalPackets - 1 - i).toByte()
                val endIndex = minOf(15 * (i + 1), command.size)
                val chunk = command.copyOfRange(15 * i, endIndex)
                val paddedChunk = ByteArray(20)
                System.arraycopy(prefix, 0, paddedChunk, 0, 3)
                paddedChunk[3] = packetNum
                paddedChunk[4] = EMPTY_BYTE
                System.arraycopy(chunk, 0, paddedChunk, 5, chunk.size)
                result.add(paddedChunk)
            }
            return result
        }

        // JSON string to ByteArray
        fun jsonStringToByteArray(jsonString: String): ByteArray {
            return jsonString.toByteArray(StandardCharsets.UTF_8)
        }

        // JSONObject to ByteArray
        fun jsonObjectToByteArray(jsonObject: JSONObject): ByteArray {
            return jsonObject.toString().toByteArray(StandardCharsets.UTF_8)
        }
    }
}