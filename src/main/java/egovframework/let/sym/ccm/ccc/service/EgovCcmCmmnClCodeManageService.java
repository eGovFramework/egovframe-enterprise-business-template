package egovframework.let.sym.ccm.ccc.service;

import java.util.List;

/**
 * 공통분류코드에 관한 서비스 인터페이스 클래스를 정의한다
 *
 * <pre>
 * 2009.04.01 이중호 최초 생성
 * 2011.08.31 JJY 경량환경 템플릿 커스터마이징버전 생성
 * </pre>
 *
 * @author 공통서비스 개발팀 이중호
 * @since 2009.04.01
 */
public interface EgovCcmCmmnClCodeManageService {

	/**
	 * 공통분류코드를 삭제한다.
	 */
	void deleteCmmnClCode(CmmnClCode cmmnClCode) throws Exception;

	/**
	 * 공통분류코드를 등록한다.
	 */
	void insertCmmnClCode(CmmnClCode cmmnClCode) throws Exception;

	/**
	 * 공통분류코드 상세항목을 조회한다.
	 * @return CmmnClCode(공통분류코드)
	 */
	 CmmnClCode selectCmmnClCodeDetail(CmmnClCode cmmnClCode);

	/**
	 * 공통분류코드 목록을 조회한다.
	 * @return List(공통분류코드 목록)
	 */
	List<?> selectCmmnClCodeList(CmmnClCodeVO searchVO) throws Exception;

    /**
	 * 공통분류코드 총 갯수를 조회한다.
     * @return int(공통분류코드 총 갯수)
     */
    int selectCmmnClCodeListTotCnt(CmmnClCodeVO searchVO) throws Exception;

	/**
	 * 공통분류코드를 수정한다.
	 */
	void updateCmmnClCode(CmmnClCode cmmnClCode) throws Exception;

}
