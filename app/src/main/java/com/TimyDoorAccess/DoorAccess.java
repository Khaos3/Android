package com.TimyDoorAccess;

import android.util.Log;

@SuppressWarnings("unused")

public class DoorAccess {
	public static int nFingerPrintMaxUser = 0;
	public static int nFingerPrintEnrollTimes = 4;
	public static int nFingerPrintFeatureSize = 8192;
	public static int nFingerPrintMatchLevel = 3;
	public static int nFingerPrintDataSegmentSize = 512;

	// Init
	// Input:
	//     nBps232 ---- RS232 baudrate (9600, 19200, 38400, 57600, 115200 ..., 0 indicate not open RS232 )
	//     nBps485 ---- RS485 baudrate (9600, 1920, 38400, 57600, 115200 ..., 0 indicate not open RS485）
	// Output: None
	// Return: 0 - success, -1: fail
	// remark: must call first
	public static int Init(int nBps232, int nBps485)
	{
		int ret = Initialize(nBps232, nBps485);
		if(ret == 0) {
			int[] nEnrollTimes = new int[1], nFeatureSize = new int[1], nMaxUser = new int[1], nMatchLevel = new int[1], nDataSegmentSize = new int[1];
			if(FP_GetSysParam(nEnrollTimes, nFeatureSize, nMaxUser, nMatchLevel, nDataSegmentSize, null) == 0) {
				nFingerPrintMaxUser = nMaxUser[0];
				nFingerPrintEnrollTimes = nEnrollTimes[0];
				nFingerPrintFeatureSize = nFeatureSize[0];
				nFingerPrintMatchLevel = nMatchLevel[0];
				nFingerPrintDataSegmentSize = nDataSegmentSize[0];
			}
		}
		return ret;
	}

	// Called by Init. App should call Init
	private static native int Initialize(int nBps232, int nBps485);

	// Uninit
	// Input: None
	// Output: None
	// Return: None
	// Remark: must call last
	public static native void Uninit();

	// Open door by IO
	// Input:
	//    nDelayMilliSeconds ---- delay milliseconds to close door, -1 indicate not close automatically
	// Output: None
	// Return: 0 - success, -1: fail
	public static native int OpenDoorIO(int nDelayMilliSeconds);

	// Close door by IO
	// Input: None
	// Output: None
	// Return: 0 - success, -1: fail
	public static native int CloseDoorIO();

	// Open door by WIEGEND
	// Input:
	//     bWG34 ---- Wiegand mode: 0-WG26, 1-WG34
	//     nCardNo ---- Card number
	// Output: None
	// Return: 0 - success, -1: fail
	public static native int OpenDoorWG(boolean bWG34, int nCardNo);

	// Door magnetic detection
	// Input: None
	// Output: None
	// Return:
	//     1 ---- Open
	//     0 ---- Closed
	//    -1 ---- Device not support
	public static native int GetDoorMagnetic();

	// Bell detection
	// Input: None
	// Output: None
	// Return:
	//     true ---- Bell ON
	//     false ---- Bell OFF
	public static native boolean IsBell();

	// Ring bell
	// Input: None
	// Output: None
	// Return: None
	public static native void RingBell();

	// Read card
	// Input: None
	// Output: None
	// Return:
	//     0 ---- No card
	//     Others ---- Card number
	public static native int ReadCard();

	// Turn on the LED
	// Input: None
	// Output: None
	// Return: None
	public static native void LedOn();

	// Turn off the LED
	// Input: None
	// Output: None
	// Return: None
	public static native void LedOff();

	// Send data to RS232
	// Input:
	//     data ---- Output data
	//     len ---- Length of data
	// Output: None
	// Return: 0 - success, -1: fail
	public static native int SendDataRS232(byte[] data, int len);

	// Receive data from RS232
	// Input:
	//     nBufLen ---- Length of the buffer to store the data received
	//     nWaitMs ---- Milliseconds to wait ( >0 Milliseconds to wait the data，=0 Do not wait，<0 Wait until the data received [Strongly NOT recommended to keep waiting and suspended the caller where no data]）
	// Output:
	//     buff ---- The buffer to fill the data received
	// Return:
	//     >0 ---- Length of the data received
	//     =0 ---- No data received
	//     -1 ---- Invalid parameters
	//     -2 ---- Receive data fail (Need to reinitialize to reopen the port)
	public static native int RecvDataRS232(byte[] buff, int nBufLen, int nWaitMs);

	// Send data to RS485
	// Input:
	//     addr ---- RS485 address of the target device
	//     data ---- Output data
	//     len ---- Length of data
	// Output: None
	// Return: 0 - success, -1: fail
	public static native int SendDataRS485(byte addr, byte[] data, int len);

	// Send data to RS485
	// Input:
	//     data ---- Output data (Usually, the first byte is the RS485 address of the target device)
	//     len ---- Length of data
	// Output: None
	// Return: 0 - success, -1: fail
	public static native int SendDataRS485(byte[] data, int len);

	// Receive data from RS485
	// Input:
	//     nBufLen ---- Length of the buffer to store the data received
	//     nWaitMs ---- Milliseconds to wait ( >0 Milliseconds to wait the data，=0 Do not wait，<0 Wait until the data received [Strongly NOT recommended to keep waiting and suspended the caller where no data]）
	// Output:
	//     buff ---- The buffer to fill the data received (Usually, the first byte of the received data is the RS485 address of the target device)
	// Return:
	//     >0 ---- Length of the data received
	//     =0 ---- No data received
	//     -1 ---- Invalid parameters
	//     -2 ---- Receive data fail (Need to reinitialize to reopen the port)
	public static native int RecvDataRS485(byte[] buff, int nBufLen, int nWaitMs);

	//////////////////////////////////////////////////////////////////////////////////////////////

	// Start search fingprint automatically
	// Input: None
	// Output: None
	// Return: 0 - success, -1: fail
	public static native int FP_StartSearch();

	// Stop search fingprint automatically
	// Input: None
	// Output: None
	// Return: None
	public static native void FP_StopSearch();

	// Get result of search automatically
	// Input: None
	// Output: None
	// Return:
	//     -1 ---- fail
	//     0 ---- Not match
	//     Others ---- Index of fingerprint matched
	public static native int FP_Read();

	// Send a command to the fingerprint device and get response data
	// Input:
	//     cmd ---- command to send
	//     param ---- param to send
	//     param_len ---- length of the param
	// Output:
	//     response ---- response data where succesfully
	//     nResponseLen ---- Length of the response data
	//     data ---- Extend data returned by the device
	//     nDataLen ---- Length of the extend data
	// Return: 0 - success, Others: error code
	public static native int FP_SendCommand(int cmd);
	public static native int FP_SendCommand(int cmd, byte[] param, int param_len);
	public static native int FP_SendCommand(int cmd, byte[] param, int param_len, byte[] response, int[] nResponseLen);
	public static native int FP_SendCommand(int cmd, byte[] param, int param_len, byte[] response, int[] nResponseLen, byte[] data, int[] nDataLen);

	// Send data to the fingerprint device
	// Input:
	//     data ---- Data to send
	//     len ---- Length of the data
	// Output: None
	// Return: 0 - success, Others: error code
	public static native int FP_SendData(byte[] data, int len);

	// Get fingerprint system param
	// Input: None
	// Output:
	//     nEnrollTimes ---- Times to be enrolled
	//     nFeatureSize ---- Feature size of a fingerprint
	//     nMaxUser ---- Max number of fingerprint can be supported
	//     nMatchLevel ---- Match level
	//     nDataSegmentSize ---- Data segment size to be received
	//     nBaudrate ---- Baudrate(BPS) of port
	// Return: 0 - success, Others: error code
	public static native int FP_GetSysParam(int[] nEnrollTimes, int[] nFeatureSize, int[] nMaxUser, int[] nMatchLevel, int[] nDataSegmentSize, int[] nBaudrate);

	// Enroll a fingerprint
	// Input:
	//     nIndex ---- Index of fingerprint
	// Output: None
	// Return: 0 - success, Others: error code
	public static native int FP_Enroll(int nIndex);

	// Vefify fingerprint (1:1)
	// Input:
	//     nIndex ---- Index of fingerprint to be verified
	// Output:
	//     score ---- Score of matched
	// Return: 0 - success, Others: error code
	public static native int FP_Match(int nIndex, int[] score);

	// Search fingerprint (1:N)
	// Input: None
	// Output:
	//     nIndex ---- Matched index where successfully
	//     score ---- Score of matched
	// Return: 0 - success, Others: error code
	public static native int FP_Search(int[] nIndex, int[] score);

	// Remove a fingerprint
	// Input:
	//     nIndex ---- Index to be removed
	// Output: None
	// Return: 0 - success, Others: error code
	public static native int FP_Remove(int nIndex);

	// Clear all fingerprints
	// Input: None
	// Output: None
	// Return: 0 - success, Others: error code
	public static native int FP_Empty();

	//////////////////////////////////////////////////////////////////////////////////////////////

	// Start to test the alcoholility
	// Input: None
	// Output: None
	// Return:
	//     0 ---- Success
	//    -1 ---- Fail. The alcoholicity tester not found
	public static native int ALCOHOLICITY_Start();

	// Get the result of alcoholicity
	// Input: None
	// Output: data ---- The test result, must malloc at least 2 bytes before call the function
	// Return:
	//	 0 ---- Get the work state, data[0] is state-code
	//	 1 ---- Get the test result，data[0] is alcoholicity（mg/mL）, data[1] is alarm state
	//	-1 ---- Fail. The alcoholicity tester not found
	// Remark: Must malloc at least 2 bytes for the output param before call the function
	public static native int ALCOHOLICITY_GetResult(byte[] data);

	// Get the work parameters of the alcoholicity tester
	// Input: None
	// Output: param ---- The work parameters, must malloc at least 4 bytes before call the function
	// Return:
	//	 0 ---- Success to get the work parameters:
	//	          data[0] is the alcoholicity drink threshold
	//	          data[1] is the alcoholicity drunk threshold
	//	          data[2] is the blow time (seconds)
	//	          data[3] is the blow pressure
	//	-1 ---- Fail. The alcoholicity tester not found
	// Remark: Must malloc at least 4 bytes for the output param before call the function
	public static native int ALCOHOLICITY_GetParam(byte[] param);

	// Set the work parameters of the alcoholicity tester
	// Input:
	//     param ---- The work parameters to set:
	//         data[0] is the alcoholicity drink threshold, data[1] is the alcoholicity drunk threshold. Fill zero to both to ignore the alcoholicity thresholds
	//         data[2] is the blow time, must between 1 and 10 (seconds). Fill zero to ignore the blow time
	//         data[3] is the blow pressure, must between 2 and 200. Fill zero to ignore the blow pressure
	// Output: None
	// Return:
	//     0 ---- Success
	//    -1 ---- Fail. Bad parameters
	//    -2 ---- Fail. The alcoholicity tester not found
	// Remark: The alcoholicity drink/drunk threshold must between 15 and 220 (mg/mL), and the drunk threshold must greater than the drink threshold
	public static native int ALCOHOLICITY_SetParam(byte[] param);

	///////////////////////////////////////////////////////////////////////////////////////////////////////////////////
	//                                                                                                               //
	//  Load library                                                                                                  //
	//                                                                                                               //
	///////////////////////////////////////////////////////////////////////////////////////////////////////////////////
	static {
		try {
			System.loadLibrary("TimyDoorAccess");
		} catch (Throwable e) {
			Log.e("LoadLibrary", "Load libTimyDoorAccess.so fail：" + e.getMessage());
		}
	}
}