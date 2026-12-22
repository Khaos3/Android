package com.rk3568.idfacesdk;

// 请注意 ! 本接口文件必须放在目录 com\rk3568\idfacesdk\ 下面，不得更改目录，否则APP运行时会因找不到本接口定义的方法而无法运行
// 请注意 ! 本接口文件必须放在目录 com\rk3568\idfacesdk\ 下面，不得更改目录，否则APP运行时会因找不到本接口定义的方法而无法运行
// 请注意 ! 本接口文件必须放在目录 com\rk3568\idfacesdk\ 下面，不得更改目录，否则APP运行时会因找不到本接口定义的方法而无法运行

import android.util.Log;

@SuppressWarnings("unused")

// 人脸识别 SDK 接口类
public class IdFaceSdk {

	// 获取SDK版本（可不调用）
	// 输入参数：无
	// 输出参数：无
	// 返回：SDK版本号
	// 备注：可不调用，任何时候均可调用
	public static native int Ver();

	// SDK初始化
	// 输入参数：
	//     strCachePath ---- 本APP的cache目录，需要此目录有可读写权限，且能根据上级目录找到lib目录加载模型文件（可参考DEMO例程获取cache目录）
	// 输出参数：无
	// 返回：成功返回0，许可无效返回-1，算法初始化失败返回-2
	// 备注：检测人脸、质量检测、活体检测、获取特征大小、提取特征、一对一及一对多等功能接口都必须在SDK初始化成功后才能调用
	//      本接口要求能根据cache目录的上级目录找到LIB目录且模型文件必须放置在LIB目录
	public static native int Init(String strCacheDir);

	// SDK初始化(允许指定独立的库文件及临时文件目录)
	// 输入参数：
	//     strLibPath ---- SDK依赖的模型文件所在目录
	//     strCachePath ---- 临时文件目录，需要此目录有可读写权限（可参考DEMO例程获取cache目录）
	// 输出参数：无
	// 返回：成功返回0，许可无效返回-1，算法初始化失败返回-2
	// 备注：检测人脸、质量检测、活体检测、获取特征大小、提取特征、一对一及一对多等功能接口都必须在SDK初始化成功后才能调用
	//       本接口支持模型文件所在目录与临时文件目录任意指定
	public static native int InitEx(String strLibDir, String strCacheDir);

	// SDK反初始化
	// 输入参数：无
	// 输出参数：无
	// 返回：无
	// 备注：必须在初始化成功后调用，反初始化后不能再调用除获取SDK版本及SDK初始化外的任何功能接口
	public static native void Uninit();

	// 检测单个（最大的）人脸
	// 输入参数：
	//     bRgb24 ---- RGB24格式的图象数据
	//     nWidth ---- 图象数据宽度（象素单位）
	//     nHeight ---- 图象数据高度（象素单位）
	// 输出参数：sFaceResult ---- 结构体存放检测到的人脸参数（人脸及眼睛等坐标位置及角度等，调用前必须分配有效的空间）
	// 返回：返回1表示检测到人脸，0表示无人脸，-1表示未授权，-2表示参数错误，其它表示内部错误
	public static native int DetectFace(byte[] bRgb24, int nWidth, int nHeight, FACE_DETECT_RESULT sFaceResult);

	// 检测单个（最大的）人脸, 支持NV21格式，支持旋转与镜象，支持中间区域检测以加快检测速度
	// 输入参数：
	//     nFmt ---- 输入源图象数据格式（0：YUV420P, 1: NV12，2: NV21）
	//     bSrcImg ---- 输入源图象数据
	//     nWidth ---- 输入源图象的宽度（象素单位）
	//     nHeight ---- 输入源图象的高度（象素单位）
	//     nLeft ---- 检测区域左上角X坐标(相对于输入源图象，全图检测时填0)
	//     nTop ---- 检测区域左上角Y坐标(相对于输入源图象，全图检测时填0)
	//     nRight ---- 检测区域右下角X坐标(相对于输入源图象，全图检测时也可填0)
	//     nBottom ---- 检测区域右下角Y坐标(相对于输入源图象，全图检测时也可填0)
	//     nRotate ---- 旋转（对输入源图象旋转，0：不旋转，90：顺时针旋转90度, 180: 旋转180，270：顺时针旋转270度）
	//     bMirror ---- 左右镜象（相对于旋转后的图象，0：左右不镜象，1：左右镜象）
	// 输出参数:
	//     bRgb24 ---- 输出的RGB24格式图象数据(裁减、旋转和镜象后的图象数据)
	//     nNewWidth ---- 输出图象的宽度(裁减、旋转和镜象后的图象宽度)
	//     nNewHeight ---- 输出图象的高度(裁减、旋转和镜象后的图象宽度)
	//     sFaceResult ---- 检测到的人脸参数（人脸及眼睛等坐标位置及角度等，相对于裁减、旋转和镜象后的图象，调用前必须分配有效的空间）
	// 返回：返回1表示检测到人脸，0表示无人脸，-1表示未授权，-2表示参数错误，其它表示内部错误
	// 备注：1. 使用此接口的检测结果来提取特征或检测活体时，必须使用这里的输出图象、输出图象的宽高和检测到的人脸参数做为参数
	//       2. 界面上需要画人脸人眼等坐标时，需要对检测出的人脸坐标参数根据裁减、旋转和镜象情况进行校正
	public static native int DetectFaceEx(int nFmt, byte[] bSrcImg, int nWidth, int nHeight, int nLeft, int nTop, int nRight, int nBottom, int nRotate, int bMirror, byte[] bRgb24, int[] nNewWidth, int[] nNewHeight, FACE_DETECT_RESULT sFaceResult);

	// 检测多人脸
	// 输入参数：
	//     bRgb24 ---- RGB24格式的图象数据
	//     nWidth ---- 图象数据宽度（象素单位）
	//     nHeight ---- 图象数据高度（象素单位）
	//     nMaxFace ---- 最多支持的人脸个数
	// 输出参数：
	//     sFaceResult ---- 结构体存放检测到的人脸参数（人脸及眼睛等坐标位置及角度等，调用前必须分配 nMaxFace 个对象空间）
	// 返回：返回检测到的人脸个数，0表示无人脸，-1表示未授权，-2表示参数错误，其它表示内部错误
	// 备注: sFaceResult 需分配不少于 nMaxFace 个对象空间，实际填充的人脸参数个数以返回的人脸个数为准
	public static native int DetectAllFaces(byte[] bRgb24, int nWidth, int nHeight, int nMaxFace, FACE_DETECT_RESULT[] sFaceResult);

	// 检测多人脸，支持NV21格式，支持旋转与镜象
	// 输入参数：
	//     nFmt ---- 输入源图象数据格式（0：YUV420P, 1: NV12，2: NV21）
	//     bSrcImg ---- 输入源图象数据
	//     nWidth ---- 输入源图象的宽度（象素单位）
	//     nHeight ---- 输入源图象的高度（象素单位）
	//     nRotate ---- 旋转（对输入源图象旋转，0：不旋转，90：顺时针旋转90度, 180: 旋转180，270：顺时针旋转270度）
	//     bMirror ---- 左右镜象（相对于旋转后的图象，0：左右不镜象，1：左右镜象）
	//     nMaxFace ---- 最多支持的人脸个数
	// 输出参数:
	//     bRgb24 ---- 输出的RGB24格式图象数据(裁减、旋转和镜象后的图象数据)
	//     nNewWidth ---- 输出图象的宽度(裁减、旋转和镜象后的图象宽度)
	//     nNewHeight ---- 输出图象的高度(裁减、旋转和镜象后的图象宽度)
	//     sFaceResult ---- 检测到的人脸参数（人脸及眼睛等坐标位置及角度等，相对于裁减、旋转和镜象后的图象，调用前必须分配nMaxFace 个对象空间）
	// 返回：返回检测到的人脸个数，0表示无人脸，-1表示未授权，-2表示参数错误，其它表示内部错误
	// 备注：1. sFaceResult 需分配不少于 nMaxFace 个对象空间，实际填充的人脸参数个数以返回的人脸个数为准
	//       2. 使用此接口的检测结果来提取特征时，必须使用这里的输出图象、输出图象的宽高和检测到的人脸参数做为参数
	//       3. 界面上需要画人脸人眼等坐标时，需要对检测出的人脸坐标参数根据裁减、旋转和镜象情况进行校正
	public static native int DetectAllFacesEx(int nFmt, byte[] bSrcImg, int nWidth, int nHeight, int nRotate, int bMirror, int nMaxFace, byte[] bRgb24, int[] nNewWidth, int[] nNewHeight, FACE_DETECT_RESULT[] sFaceResult);

	// 检测人脸质量级别
	// 输入参数：
	//     bRgb24 ---- RGB24格式的图象数据
	//     nWidth ---- 图象数据宽度
	//     nHeight ---- 图象数据高度
	//     sFaceResult ---- 检测到的人脸参数（必须将检测人脸返回的结果原样传入）
	// 输出参数：sFaceQualityLevel ---- 返回人脸质量
	// 返回：成功返回0，未授权返回-1，参数错误返回-2，失败返回其它
	public static native int FaceQualityLevel(byte[] bRgb24, int nWidth, int nHeight, FACE_DETECT_RESULT sFaceResult, FACE_QUALITY_LEVEL sFaceQualityLevel);

	// 检测口罩
	// 输入参数：
	//     bRgb24 ---- RGB24格式的图象数据
	//     nWidth ---- 图象数据宽度
	//     nHeight ---- 图象数据高度
	//     sFaceResult ---- 检测到的人脸参数（必须将检测人脸返回的结果原样传入）
	// 输出参数：无
	// 返回：未戴口罩返回0，口罩未遮住鼻子返回1，口罩遮住鼻子返回2，失败返回负值
	public static native int FaceMask(byte[] bRgb24, int nWidth, int nHeight, FACE_DETECT_RESULT sFaceResult);

	// 检测年龄性别
	// 输入参数：
	//     bRgb24 ---- RGB24格式的图象数据
	//     nWidth ---- 图象数据宽度
	//     nHeight ---- 图象数据高度
	//     sFaceResult ---- 检测到的人脸参数（必须将检测人脸返回的结果原样传入）
	// 输出参数：
	//     pnAge ---- 返回年龄（0-100）
	//     pnGender ---- 返回性别（1-male, 0-female）
	// 返回：检测成功返回0，失败返回负值
	public static native int DetectAge(byte[] bRgb24, int nWidth, int nHeight, FACE_DETECT_RESULT sFaceResult, int[] pnAge, int[] pnGender);

	// 检测安全帽
	// 输入参数：
	//     bRgb24 ---- RGB24格式的图象数据
	//     nWidth ---- 图象数据宽度
	//     nHeight ---- 图象数据高度
	//     sFaceResult ---- 检测到的人脸参数（必须将检测人脸返回的结果原样传入）
	// 输出参数：无
	// 返回：未戴安全帽返回0，已戴安全帽返回1，失败返回负值
	public static native int FaceHelmet(byte[] bRgb24, int nWidth, int nHeight, FACE_DETECT_RESULT sFaceResult);

	// 获取特征码大小
	// 输入参数：无
	// 输出参数：无
	// 返回：特征码大小
	public static native int FeatureSize();

	// 提取特征码
	// 输入参数：
	//     bRgb24 ---- RGB24格式的图象数据
	//     nWidth ---- 图象数据宽度
	//     nHeight ---- 图象数据高度
	//     sFaceResult ---- 检测到的人脸参数（必须将检测人脸返回的结果原样传入）
	// 输出参数：bFeature ---- 特征码（调用前必须分配有效的空间）
	// 返回：成功返回0，未授权返回-1，参数错误返回-2，失败返回其它
	public static native int FeatureGet(byte[] bRgb24, int nWidth, int nHeight, FACE_DETECT_RESULT sFaceResult, byte[] bFeature);

	// 一对一特征比对
	// 输入参数：
	//     bFeature1 ---- 第1个人脸特征
	//     bFeature2 ---- 第2个人脸特征
	// 输出参数：无
	// 返回：返回两个人脸特征对应的人脸的相似度（0-100）
	public static native int FeatureCompare(byte[] bFeature1, byte[] bFeature2);

	///////////////////////////////////////////////////////////////////////////////////////////////////////////////////
	//                                                                                                               //
	//  以下为一对多比对接口，对于目标人员较多且相对固定的场景，效率远比循环调用一对一接口时要高得多                 //
	//                                                                                                               //
	///////////////////////////////////////////////////////////////////////////////////////////////////////////////////

	// 创建一对多特征比对列表
	// 输入参数：nMaxFeatureNum ---- 列表能容纳的最大特征数
	// 输出参数：无
	// 返回：返回特征比对列表句柄，为0表示创建列表失败
	// 备注：能容纳的最大特征数越大，则消耗的内存越多，另外实际支持的最大特征数可能受加密狗限制
	public static native int ListCreate(int nMaxFeatureNum);

	// 向一对多特征比对列表加入目标特征
	// 输入参数：
	//        hList ---- 目标特征要加入的特征比对列表句柄
	//        nPos ---- 指针非空时存放特征插入位置，位置值为0表示插到列表最前面，为-1或大于当前列表中的特征数则表示插到列表最后面
	//        bFeatures ---- 要插入的目标特征码，多个特征按特征码大小（FeatureSize函数接口返回的值）对齐
	//        nFeatureNum ---- 要插入的特征数量
	// 输出参数：pnPos ---- 指针非空时返回第一个特征的插入位置
	// 返回：返回当前列表的总特征数
	public static native int ListInsert(int hList, int[] nPos, byte[] bFeatures, int nFeatureNum);

	// 从一对多特征比对列表中删除部分特征
	// 输入参数：
	//        hList ---- 要删除特征的特征比对列表句柄
	//        nPos ---- 要删除的特征的起始位置
	//        nFeatureNum ---- 要删除的特征数量
	// 输出参数：无
	// 返回：返回当前列表的总特征数
	public static native int ListRemove(int hList, int nPos, int nFeatureNum);

	// 清空一对多特征比对列表中的所有特征
	// 输入参数：
	//        hList ---- 要清空的一对多特征比对列表句柄
	// 输出参数：无
	// 返回：无
	// 备注：调用后列表中的实际特征数量为0（列表能容纳的最大特征数保持不变）
	public static native void ListClearAll(int hList);

	// 一对多特征比对
	// 输入参数：
	//     hList ---- 存放要参与比较的目标特征库的特征比对列表句柄
	//     bFeature ---- 要参与特征比对的源特征码
	//     nPosBegin ---- 要参与比对的目标特征的起始位置（如果比对全部目标特征，则起始位置填0）
	//     nCompareNum ---- 要参与比对的目标特征的数量（如果比对全部目标特征，则比对数量填0或-1或实际特征数或最大特征数）
	// 输出参数：nScores ---- 顺序存放与各目标特征进行比对的相似度（每个特征比对的结果均为一字节，值范围为0-100）
	// 返回：返回实际参与比对的特征数量，也是返回的相似度个数
	public static native int ListCompare(int hList, byte[] bFeature, int nPosBegin, int nCompareNum, byte[] nScores);

	// 销毁一对多特征比对列表
	// 输入参数：
	//        hList ---- 要销毁的一对多特征比对列表句柄
	// 输出参数：无
	// 返回：无
	// 备注：特征比对列表不再使用时需调用此接口释放资源
	public static native void ListDestroy(int hList);

	///////////////////////////////////////////////////////////////////////////////////////////////////////////////////
	//                                                                                                               //
	//  以下为活体检测接口                                                                                            //
	//                                                                                                               //
	///////////////////////////////////////////////////////////////////////////////////////////////////////////////////

	// 双目活体检测（需要双模彩色和红外图象）
	// 输入参数：
	//     nWidth ---- 图象数据宽度（象素单位）
	//     nHeight ---- 图象数据高度（象素单位）
	//     bColorRgb24 ---- RGB24格式的彩色图象数据，为空时表示进行红外单目活检
	//     sColorFaceResult ---- 彩色图象检测出的人脸参数（调用 DetectFace 对彩色图象检测出的结果，传入此参数检测效率最高）
	//     bBwRgb24 ---- RGB24格式的红外图象数据，为空时表示进行彩色单目活检
	//     sBwFaceResult ---- 红外图象检测出的人脸参数（调用 DetectFace 对黑白图象检测出的结果，传入此参数检测效率最高）
	// 输出参数：
	//     nScores ---- 输出活检分数（双目活检时彩色活检分数存入nScores[0]，红外活检分数存入nScores[1]；单目活检时分数存入nScores[0]），调用前至少分配2个整数空间，传空值表示不需要返回分数
	// 返回值：
	//    1 ---- 已确认是活体,本轮结果无需继续检测
	//    0 ---- 本帧不确认是活体,需继续检测
	//   -1 ---- 活体检测功能未授权
	//   -2 ---- 参数错误
	//   -X ---- 内部错误
	// 备注：
	//    1. LiveDetect 调用前需要同时对彩色图象和红外图象进行人脸检测，并且都能检测到人脸，然后才能调用本接口并将检测结果传入；如果彩色与红外图象中只有一个能检测到活体，则直接判为非活体；如果彩色与红外图象均检测不到人脸，则直接认定相机前没有人
	//    2. LiveDetectImg 调用前不需要对图象进行人脸检测，直接调用并传入彩色和红外图象（内部会先对两个图象检测人脸然后判别是否活体，检测效率最低）
	//    3. 过程中只要一次确认是活体，则本轮结果确认为活体，但人脸丢失时仍需重新检活；如超时仍无一次确认是活体，则本轮结果确认为非活体
	//    4. 自定义阈值时，需彩色和红外分数均达到阈值方能判定为活体
	public static native int LiveDetect(int nWidth, int nHeight, byte[] bColorRgb24, FACE_DETECT_RESULT sColorFaceResult, byte[] bBwRgb24, FACE_DETECT_RESULT sBwFaceResult, int[] nScores);
	public static native int LiveDetectImg(int nWidth, int nHeight, byte[] bColorRgb24, byte[] bBwRgb24, int[] nScores);

	// 单目活体检测（只需要单路图象，彩色或红外均支持）
	// 输入参数：
	//     nCameraType ---- 采集设备类型（0-彩色相机，1-红外相机）
	//     nWidth ---- 图象数据宽度（象素单位）
	//     nHeight ---- 图象数据高度（象素单位）
	//     bRgb24 ---- RGB24格式的图象数据
	//     sFaceResult ---- 图象检测出的人脸参数（调用 DetectFace 对图象检测出的结果，传入此参数检测效率最高）
	// 输出参数：
	//     nScore ---- 活检分数（存入nScores[0]中），调用前需分配空间，传空值表示不需要返回分数
	// 返回值：
	//    1 ---- 已确认是活体,本轮结果无需继续检测
	//    0 ---- 本帧不确认是活体,需继续检测
	//   -1 ---- 活体检测功能未授权
	//   -2 ---- 参数错误
	//   -X ---- 内部错误
	// 备注：
	//    1. LiveDetectOneCamera 调用前需要先对图象进行人脸检测，并能检测到人脸，然后再调用本接口并将检测结果传入；如果图象不能检测到活体，则可认定相机前没有人
	//    2. LiveDetectImgOneCamera 调用前不需要先对图象进行人脸检测，直接调用本接口并传入图象数据（内部会先对图象检测人脸然后判别是否活体，检测效率最低）
	//    3. 过程中只要一次确认是活体，则本轮结果确认为活体，但人脸丢失时仍需重新检活；如超时仍无一次确认是活体，则本轮结果确认为非活体
	public static native int LiveDetectOneCamera(int nCameraType, int nWidth, int nHeight, byte[] bRgb24, FACE_DETECT_RESULT sFaceResult, int[] nScore);
	public static native int LiveDetectImgOneCamera(int nCameraType, int nWidth, int nHeight, byte[] bRgb24, int[] nScore);

	///////////////////////////////////////////////////////////////////////////////////////////////////////////////////
	//                                                                                                               //
	//  以下为扩展接口                                                                                                //
	//                                                                                                               //
	///////////////////////////////////////////////////////////////////////////////////////////////////////////////////

	// 设置活体检测的判活阈值
	// 输入参数：threshold ---- 想要设置的阈值,支持的阈值范围为 30~70，默认值为50.
	// 输出参数：无
	// 返回值：无
	// 备注：设置过高的阈值则真人也难判别为活体，设置过低的阈值会导致照片也可能误判为活体。建议保持默认值或在默认值左右微调
	//       任何时候调用均有效
	public static native void SetLiveFaceThreshold(int threshold);

	// 获取判活阈值
	// 输入参数：无
	// 输出参数：无
	// 返回值：返回当前活体检测的判活阈值（默认值为50）
	// 备注：任何时候调用均有效
	public static native int GetLiveFaceThreshold();

	// 设置安全帽检测的判定阈值
	// 输入参数：threshold ---- 要设置的阈值,支持的阈值范围为 30~85，默认值为60.
	// 输出参数：无
	// 返回值：无
	// 备注：任何时候调用均有效
	public static native void SetFaceHelmetThreshold(int threshold);

	// 获取安全帽检测的判定阈值
	// 输入参数：无
	// 输出参数：无
	// 返回值：返回当前安全帽检测的判定阈值（默认值为60）
	// 备注：任何时候调用均有效
	public static native int GetFaceHelmetThreshold();

	///////////////////////////////////////////////////////////////////////////////////////////////////////////////////
	//                                                                                                               //
	//  以下为支持应用做二次加密开放接口                                                                               //
	//                                                                                                               //
	///////////////////////////////////////////////////////////////////////////////////////////////////////////////////

	// 获取加密芯片的唯一ID
	// 输入参数：无
	// 输出参数：bHwID ---- 返回加密芯片的唯一ID（8字节二进制数据，调用前必须预分配8字节缓冲区）
	// 返回值：无
	public static native void DogGetID(byte[] bHwID);

	// 写用户数据到加密芯片
	// 输入参数：bData ---- 需要写入加密芯片中的数据
	//         nDataLen ---- 需要写入的数据长度（不超过64字节）
	// 输出参数：无
	// 返回：成功返回0，失败返回-1
	public static native int DogWriteData(byte[] bData, int nDataLen);

	// 从加密芯片读用户数据
	// 输入参数：nReadLen ---- 需要读取的数据长度（不超过64字节）
	// 输出参数：bData ---- 存放读到的数据，调用前必须分配足够的空间
	// 返回：成功返回0，失败返回-1
	// 备注：芯片未写入数据时读操作返回失败，读数据的长度如果超过写入数据的长度，超过部分返回的数据为 0x00
	public static native int DogReadData(byte[] bData, int nReadLen);

	///////////////////////////////////////////////////////////////////////////////////////////////////////////////////
	//                                                                                                               //
	//  以下为辅助接口                                                                                                //
	//                                                                                                               //
	///////////////////////////////////////////////////////////////////////////////////////////////////////////////////

	// 读图象文件，支持BMP、JPEG、PNG文件
	// 输入参数：
	//     strFileName ---- 要解码的图象文件名
	//     nBufSize ---- 图象数据缓冲区长度，长度值小于解码数据所需空间时，解码失败只返回图象分辨率不返回数据
	//     nDepth ---- 请求解码后的图象数据的颜色深度，要求灰度图象数据时真 8，要求RGB24格式的图象数据时填 24
	// 输出参数：
	//     bBuffer ---- 解码出的图象数据，必须预先分配足够的缓冲区，或者传入空值表示只检测图象分辨率不返回数据
	//     nWidth ---- 接收图象宽度
	//     nHeight ---- 接收图象高度
	// 返回：0-成功 ，< 0 失败
	public static native int ReadImageFile(String strFileName, byte[] bBuffer, int nBufSize, int[] nWidth, int[] nHeight, int nDepth);

	// 读图象文件的角度
	// 输入参数：
	//     strFileName ---- 要解码的图象文件名
	// 输出参数：
	//     nWidth ---- 接收图象宽度
	//     nHeight ---- 接收图象高度
	// 返回：需旋转的角度（正数表示顺时针, 负数表示逆时针)
	public static native int ReadDegreeImageFile(String strFileName, int[] nWidth, int[] nHeight);

	// 读图象文件数据，支持BMP、JPEG、PNG文件数据
	// 输入参数：
	//     bFileData ---- 要读取的图象文件数据（支持原始文件数据及BASE64编码的文件数据）
	//     nFileDataSize ---- 要读取的图象文件数据大小（如果输入的文件数据是BASE64编码，则此参数为BASE64编码后的数据长度）
	//     nBufSize ---- 接收图象数据的缓冲区bRgbBufferr 大小，当接收缓冲区大小为0时，只输出图象的宽度和高度
	//     nDepth ---- 要接收的图象数据的位深度（需要灰度图象时填8，需要RGB24图象时填24）
	// 输出参数：
	//     bRgbBuffer ---- 接收图象数据，必须分配足够大的缓冲区并且将分配的缓冲区大小通过nBufSize参数传入
	//     nWidth ---- 接收图象宽度
	//     nHeight ---- 接收图象高度
	// 返回：0-成功 ，< 0 失败
	public static native int ReadImageFileData(byte[] bFileData, int nFileDataSize, byte[] bRgbBuffer, int nBufSize, int[] nWidth, int[] nHeight, int nDepth);

	// 读图象文件的角度
	// 输入参数：
	//     strFileName ---- 要解码的图象文件名
	// 输出参数：
	//     nWidth ---- 接收图象宽度
	//     nHeight ---- 接收图象高度
	// 返回：需旋转的角度（正数表示顺时针, 负数表示逆时针)
	public static native int ReadDegreeImageFileData(byte[] bFileData, int nFileDataSize, int[] nWidth, int[] nHeight);

	// RGB24或灰度图象数据保存为JPEG文件
	// 输入参数：
	//     strFileName ---- 要保存的JPEG文件名
	//     bData ---- RGB24或灰度图象数据
	//     nWidth ---- 图象宽度
	//     nHeight ---- 图象高度
	//     nDepth ---- 图象数据的颜色深度，灰度图象数据必须为 8，RGB24图象数据必须为 24
	//     nQuality ---- 图象质量（范围：0-100, 值越大图象质量超好文件也越大，建议一般场景为 75，要求高图象质量时为 95）
	// 输出参数：无
	// 返回：0-成功 ，< 0 失败
	public static native int SaveJpegFile(String strFileName, byte[] bData, int nWidth, int nHeight, int nDepth, int nQuality);

	// RGB24或灰度图象数据编码成JPEG文件数据
	// 输入参数：
	//     bRgbData ---- RGB24格式的图象数据
	//     nWidth ---- 图象宽度
	//     nHeight ---- 图象高度
	//     nDepth ---- 要保存的图象类型（24--保存彩色图象，其它-保存灰度图象）
	//     nQuality ---- 要保存的图象文件质量（0-100，参考值90）
	//     nBufSize ---- bFileDataBuffer分配的大小
	// 输出参数：
	//     bFileDataBuffer ---- 用于保存JPEG编码后的文件数据的缓冲区（调用前需分配足够的内存空间并通过nBufSize参数传入分配的空间大小）
	//     nFileDataSize ---- 接收JPEG编码后的文件数据长度（如文件数据缓冲区分配不足，也会返回所需的缓冲区长度）
	// 返回值：
	//     0 ---- 成功
	//     非0 ---- 失败
	public static native int SaveJpegFileData(byte[] bRgbData, int nWidth, int nHeight, int nDepth, int nQuality, byte[] bFileDataBuffer, int nBufSize, int[] nFileDataSize);

	// 旋转镜象RGB24图象数据
	// 输入参数：
	//     bRgbDataSrc ---- 旋转前的原始图象数据
	//     nWidth ---- 旋转前的图象宽度
	//     nHeight ---- 旋转前的图象高度
	//     nDegree ---- 旋转的角度（支持0、±90、±180、±270，正数表示右转，负数表示左转，0表示不旋转）
	//     nMirror ---- 左右镜象（0-不镜象，1-左右镜象）
	//     bRgbDataDst ---- 旋转后的目标图象数据，必须分配足够的缓冲区（不小于 nWidth * nHeight * 3）
	// 输出参数：无
	// 返回值：
	//     0 ---- 成功
	//     -1 ---- 参数错误
	//     -2 ---- 其它错误
	public static native int RotateRgb24Data(byte[] bRgbDataSrc, int nWidth, int nHeight, int nDegree, int nMirror, byte[] bRgbDataDst);

	// 裁剪小图
	// 输入参数：
	//     bRgbDataSrc ---- 原图数据（RGB24格式）
	//     nSrcWidth ---- 原图宽度
	//     nSrcHeight ---- 原图高度
	//     nLeft ---- 裁剪区域左上角X坐标
	//     nTop ---- 裁剪区域左上角Y坐标
	//     nWidth ---- 裁剪区域宽度
	//     nHeight ---- 裁剪区域高度
	//     nRate ---- 裁剪图象缩小倍数（0-不缩小，1-宽高缩小至原来的1/2，2-宽高缩小至原来的1/3，...）
	// 输出参数：
	//     bRgbDataCrop ---- 小图数据(RGB24格式，调用前需分析足够的缓冲区)
	// 返回值：
	//     0 ---- 成功
	//     -1 ---- 参数错误
	// 备注：裁剪后的图象分辨率为：宽度 = nWidth / (nRate + 1), 高度 = nHeight / (nRate + 1)
	public static native int CropImage(byte[] bRgbDataSrc, int nSrcWidth, int nSrcHeight, byte[] bRgbDataCrop, int nLeft, int nTop, int nWidth, int nHeight, int nRate);

	// YUV420P图象数据转换为RGB24图象数据
	// 输入参数：
	//     bYuv420P ---- YUV420P格式的图象数据（nFmt参数为0时，图象数据序列：Y Y Y Y ... U ... V ..., nFmt为1时，图象数据序列为：Y Y Y Y ... U V ...,nFmt为2时，图象数据序列为：Y Y Y Y ... V U ...）
	//     nWidth ---- 图象宽度
	//     nHeight ---- 图象高度
	//     nFmt ---- 图象数据格式（0：YUV420P, 1: NV12，2: NV21）
	// 输出参数：
	//     bRgb24 ---- RGB24格式的图象数据，必须预先分配足够的缓冲区
	// 返回：0-成功 ，< 0 失败
	public static native int YUV420P_TO_RGB24(byte[] bYuv420P, int nWidth, int nHeight, int nFmt, byte[] bRgb24);

	// YUV420P图象数据转换为RGB24+RGB32图象数据
	// 输入参数：
	//     bYuv420P ---- YUV420P格式的图象数据（nFmt参数为0时，图象数据序列：Y Y Y Y ... U ... V ..., nFmt为1时，图象数据序列为：Y Y Y Y ... U V ...,nFmt为2时，图象数据序列为：Y Y Y Y ... V U ...）
	//     nWidth ---- 图象宽度
	//     nHeight ---- 图象高度
	//     nFmt ---- 数据格式（0：YUV420P, 1: NV12，2: NV21）
	//     nZoom -- 缩放（0：不缩放，1：宽高缩小1倍，2：宽高缩小2倍）
	//     nRotate ---- 旋转（对输入源图象旋转，0：不旋转，90：顺时针旋转90度, 180: 旋转180，270：顺时针旋转270度）
	//     bMirror ---- 镜象（0：不镜象，1：左右镜象）
	// 输出参数：
	//     bRgb24 ---- RGB24格式的图象数据，必须预先分配足够的缓冲区
	//     iRgb32 ---- RGB32格式的图象数据，必须预先分配足够的缓冲区
	// 返回：0-成功 ，< 0 失败
	// 备注：RGB32格式的ALPHA值应是0xFF，直接调用Bitmap.setPixels后就能显示出来
	public static native int YUV420P_TO_RGB24_RGB32(byte[] bYuv420P, int nWidth, int nHeight, int nFmt, int nZoom, int nRotate, int bMirror, byte[] bRgb24, int[] iRgb32);

	// YUV422图象数据转换为RGB24图象数据
	// 输入参数：
	//     bYuv422 ---- YUV422格式的图象数据（bYExchange参数为0时，图象数据序列：U Y V Y U Y V Y ...，bYExchange参数为1时，图象数据序列为：Y U Y V Y U Y V ...）
	//     nWidth ---- 图象宽度
	//     nHeight ---- 图象高度
	//     bYExchange ---- 源数据Y与UV排列位置交换（为0表示UYVY，为1表示YUYV）
	// 输出参数：
	//     bRgb24 ---- RGB24格式的图象数据，调用前必须预先分配足够的缓冲区
	// 返回：0-成功 ，< 0 失败
	public static native int YUV422_TO_RGB24(byte[] bYuv422, int nWidth, int nHeight, int bYExchange, byte[] bRgb24);

	// RGB24图象数据转换为YUV422图象数据
	// 输入参数：
	//     bRgb24 ---- RGB24格式的图象数据
	//     nWidth ---- 图象宽度
	//     nHeight ---- 图象高度
	//     bYExchange ---- 目标数据Y与UV排列位置交换（为0表示UYVY，为1表示YUYV）
	// 输出参数：
	//     bYuv422 ---- YUV422格式的图象数据（bYExchange参数为0时，图象数据序列：U Y V Y U Y V Y ...，bYExchange参数为1时，图象数据序列为：Y U Y V Y U Y V ...）
	//                  调用前必须预先分配足够的缓冲区
	// 返回：0-成功 ，< 0 失败
	public static native int RGB24_TO_YUV422(byte[] bRgb24, int nWidth, int nHeight, int bYExchange, byte[] bYuv422);

	// YUV422图象数据转换为RGB24图象数据，支持缩放、旋转和镜像
	// 输入参数：
	//     bYuv422 ---- YUV422格式的图象数据（bYExchange参数为0时，图象数据序列：U Y V Y U Y V Y ...，bYExchange参数为1时，图象数据序列为：Y U Y V Y U Y V ...）
	//     nWidth ---- 图象宽度
	//     nHeight ---- 图象高度
	//     bYExchange ---- Y与UV排列位置交换（为0表示UYVY，为1表示YUYV）
	//     nZoom -- 缩放（0：不缩放，1：宽高缩小1倍，2：宽高缩小2倍）
	//     nRotate ---- 旋转（对输入源图象旋转，0：不旋转，90：顺时针旋转90度, 180: 旋转180，270：顺时针旋转270度）
	//     bMirror ---- 镜象（0：不镜象，1：左右镜象）
	// 输出参数：
	//     bRgb24 ---- RGB24格式的图象数据，必须预先分配足够的缓冲区
	// 返回：0-成功 ，< 0 失败
	public static native int YUV422_TO_RGB24_EX(byte[] bYuv422, int nWidth, int nHeight, int bYExchange, int nZoom, int nRotate, int bMirror, byte[] bRgb24);

	// RGB24图象数据转换为RGB32图象数据
	// 输入参数：
	//     bRgb24 ---- RGB24格式的图象数据
	//     nWidth ---- 图象宽度
	//     nHeight ---- 图象高度
	//     nZoom -- 缩放（0：不缩放，1：宽高缩小1倍，2：宽高缩小2倍）
	//     nRotate ---- 旋转（对输入源图象旋转，0：不旋转，90：顺时针旋转90度, 180: 旋转180，270：顺时针旋转270度）
	//     bMirror ---- 镜象（0：不镜象，1：左右镜象）
	// 输出参数：
	//     iRgb32 ---- RGB32格式的图象数据，必须预先分配足够的缓冲区
	// 返回：0-成功 ，< 0 失败
	// 备注：RGB32格式的ALPHA值应是0xFF，直接调用Bitmap.setPixels后就能显示出来
	public static native int RGB24_TO_RGB32(byte[] bRgb24, int nWidth, int nHeight, int nZoom, int nRotate, int bMirror, int[] iRgb32);

	// 检测图象中心区域亮度
	// 输入参数：
	//     bRgb24 ---- RGB24格式的图象数据
	//     nWidth ---- 图象宽度
	//     nHeight ---- 图象高度
	// 输出参数：无
	// 返回：图象中心区域亮度（0-100）
	public static native int GetBrightness(byte[] bRgb24, int nWidth, int nHeight);

	// 移动侦测
	// 输入参数：
	//     bRgb24 ---- RGB24格式的图象数据
	//     nWidth ---- 图象宽度
	//     nHeight ---- 图象高度
	// 输出参数：无
	// 返回：true - 有移动目标 ，false - 无移动目标
	public static native boolean GetMotionDetection(byte[] bRgb24, int nWidth, int nHeight);

	///////////////////////////////////////////////////////////////////////////////////////////////////////////////////
	//                                                                                                               //
	//  加载动态库                                                                                                    //
	//                                                                                                               //
	///////////////////////////////////////////////////////////////////////////////////////////////////////////////////
	static {
	    try {
			System.loadLibrary("IdFaceSdk");
		} catch (Throwable e) {
			Log.e("LoadLibrary", "Load libIdFaceSdk.so fail：" + e.getMessage());
		}
	}
}

