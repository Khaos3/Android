package com.rk3568.idfacesdk;

@SuppressWarnings("unused")

// Result of face detection
public class FACE_DETECT_RESULT {
	public int nFaceLeft, nFaceTop, nFaceRight, nFaceBottom; // face position
	public int nLeftEyeX, nLeftEyeY, nRightEyeX, nRightEyeY; // eyes position
	public int nMouthX, nMouthY, nNoseX, nNoseY; // nose position
	public int nAngleYaw, nAnglePitch, nAngleRoll; // angles
	public int nConfidence; // confidence
	public int nQuality; // quality
	public byte[] FaceData; // face data

	public FACE_DETECT_RESULT()
	{
		 FaceData = new byte[512];
	}
	public FACE_DETECT_RESULT(FACE_DETECT_RESULT ori)
	{
		this.nFaceLeft = ori.nFaceLeft;
		this.nFaceTop = ori.nFaceTop;
		this.nFaceRight = ori.nFaceRight;
		this.nFaceBottom = ori.nFaceBottom;
		this.nLeftEyeX = ori.nLeftEyeX;
		this.nLeftEyeY = ori.nLeftEyeY;
		this.nRightEyeX = ori.nRightEyeX;
		this.nRightEyeY = ori.nRightEyeY;
		this.nMouthX = ori.nMouthX;
		this.nMouthY = ori.nMouthY;
		this.nNoseX = ori.nNoseX;
		this.nNoseY = ori.nNoseY;
		this.nAngleYaw = ori.nAngleYaw;
		this.nAnglePitch = ori.nAnglePitch;
		this.nAngleRoll = ori.nAngleRoll;
		this.nConfidence = ori.nConfidence;
		this.nQuality = ori.nQuality;

		this.FaceData = new byte[512];
		System.arraycopy(ori.FaceData, 0, this.FaceData, 0, ori.FaceData.length);
	}
}
