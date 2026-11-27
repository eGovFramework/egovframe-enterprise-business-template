package egovframework.com.cmm.service.impl;

import org.egovframe.rte.fdl.security.userdetails.util.EgovUserDetailsHelper;
import org.springframework.stereotype.Service;

import egovframework.com.cmm.LoginVO;
import egovframework.com.cmm.util.EgovAuthorHelper;
import egovframework.let.cop.bbs.service.impl.BBSManageDAO;
import jakarta.annotation.Resource;

/**
 * 첨부파일 변경(삭제) 권한 검증 (IDOR 방지)
 * <ul>
 * <li>관리자(ROLE_ADMIN) : 모든 첨부파일</li>
 * <li>일반 사용자 : 본인이 등록한 게시물의 첨부파일, 또는 아직 게시물에 연결되지 않은 첨부파일</li>
 * </ul>
 */
@Service("EgovFileAuthService")
public class EgovFileAuthServiceImpl {

	@Resource(name = "BBSManageDAO")
	private BBSManageDAO bbsManageDAO;

	/**
	 * 로그인 사용자가 첨부파일을 변경(삭제)할 수 있는지 확인한다.
	 *
	 * @param atchFileId 복호화된 첨부파일 ID
	 * @return 변경 가능하면 true
	 */
	public boolean canAccess(String atchFileId) {
		if (atchFileId == null || atchFileId.isBlank()
				|| !Boolean.TRUE.equals(EgovUserDetailsHelper.isAuthenticated())) {
			return false;
		}
		if (EgovAuthorHelper.isAdmin()) {
			return true;
		}
		LoginVO user = EgovAuthorHelper.getLoginUser();
		if (user == null || user.getUniqId() == null) {
			return false;
		}
		if (bbsManageDAO.countArticleByAtchFileIdAndOwner(atchFileId, user.getUniqId()) > 0) {
			return true;
		}
		// 다른 사용자의 게시물에 연결된 첨부파일은 변경할 수 없다.
		return bbsManageDAO.countArticleByAtchFileId(atchFileId) == 0;
	}
}
