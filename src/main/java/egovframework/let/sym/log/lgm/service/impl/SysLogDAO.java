package egovframework.let.sym.log.lgm.service.impl;

import java.util.List;

import org.egovframe.rte.psl.dataaccess.EgovAbstractMapper;
import org.springframework.stereotype.Repository;

import egovframework.let.sym.log.lgm.service.SysLog;

/**
 * 로그관리(시스템)를 위한 데이터 접근 클래스
 *
 * <pre>
 * 2009.03.11 이삼섭 최초 생성
 * 2011.07.01 이기하 패키지 분리(sym.log -> sym.log.lgm)
 * 2011.08.31 JJY 경량환경 템플릿 커스터마이징버전 생성
 * 2026.06.20 이백행 [2026년 컨트리뷰션] 불필요한 예외 제거
 * </pre>
 *
 * @author 공통서비스개발팀 이삼섭
 * @since 2009.03.11
 */
@Repository("SysLogDAO")
public class SysLogDAO extends EgovAbstractMapper {

	/**
	 * 시스템 로그정보를 생성한다.
	 */
	public void logInsertSysLog(SysLog sysLog) {
		insert("SysLogDAO.logInsertSysLog", sysLog);
	}

	/**
	 * 시스템 로그정보를 요약한다.
	 *
	 * @param
	 */
	public void logInsertSysLogSummary() {
		insert("SysLogDAO.logInsertSysLogSummary", null);
		delete("SysLogDAO.logDeleteSysLogSummary", null);
	}

	/**
	 * 시스템 로그정보를 조회한다.
	 *
	 * @return sysLog
	 */
	public SysLog selectSysLog(SysLog sysLog) {

		return (SysLog) selectOne("SysLogDAO.selectSysLog", sysLog);
	}

	/**
	 * 시스템 로그정보 목록을 조회한다.
	 */
	public List<?> selectSysLogInf(SysLog sysLog) {
		return selectList("SysLogDAO.selectSysLogInf", sysLog);
	}

	/**
	 * 시스템 로그정보 목록의 숫자를 조회한다.
	 */
	public int selectSysLogInfCnt(SysLog sysLog) {

		return (Integer)selectOne("SysLogDAO.selectSysLogInfCnt", sysLog);
	}

}
