package egovframework.let.sym.ccm.cca.service;

import java.util.List;

/**
 * 공통코드에 관한 서비스 인터페이스 클래스를 정의한다
 *
 * <pre>
 * 2009.04.01 이중호 최초 생성
 * 2011.08.31 JJY 경량환경 템플릿 커스터마이징버전 생성
 * </pre>
 *
 * @author 공통서비스 개발팀 이중호
 * @since 2009.04.01
 */
public interface EgovCcmCmmnCodeManageService {

	/**
	 * 공통코드를 삭제한다.
	 */
	void deleteCmmnCode(CmmnCode cmmnCode) throws Exception;

	/**
	 * 공통코드를 등록한다.
	 */
	void insertCmmnCode(CmmnCode cmmnCode) throws Exception;

	/**
	 * 공통코드 상세항목을 조회한다.
	 * @return CmmnCode(공통코드)
	 */
	CmmnCode selectCmmnCodeDetail(CmmnCode cmmnCode) throws Exception;

	/**
	 * 공통코드 목록을 조회한다.
	 * @return List(공통코드 목록)
	 */
	List<?> selectCmmnCodeList(CmmnCodeVO searchVO) throws Exception;

    /**
	 * 공통코드 총 갯수를 조회한다.
     * @return int(공통코드 총 갯수)
     */
    int selectCmmnCodeListTotCnt(CmmnCodeVO searchVO) throws Exception;

	/**
	 * 공통코드를 수정한다.
	 */
	void updateCmmnCode(CmmnCode cmmnCode) throws Exception;

}
