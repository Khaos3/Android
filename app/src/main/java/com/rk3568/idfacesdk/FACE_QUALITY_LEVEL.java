package com.rk3568.idfacesdk;

@SuppressWarnings("unused")

// Face quality level
public class FACE_QUALITY_LEVEL {
	public int facesize; // Face size level：0-Normal，1-A bit small，2-Very small，3-Too small
	public boolean posture; // posture：false - Normal，true - Angles are too wide
	public boolean half; // Integrity: false-Normal，true-half face
	public boolean mask; // Mask: false-Normal，true-Mask
	public boolean glasses; // Glasses: false-No glasses，true-With glasses
	public int lefteye, righteye; // Eyes open degree (0-100, less than 20 indicate the eye closed)
	public int gape; // Mouth open degree(0-100, less than 20 indicate the mouth closed)
	public boolean blur; // blur：false-Normal，true-Blur
	public int bright; // bright：0-Normal，1-Dark，2-Over exposure
	public int light; // light direction: 0-Normal，1-Size，2-Top, 3-Back
}
