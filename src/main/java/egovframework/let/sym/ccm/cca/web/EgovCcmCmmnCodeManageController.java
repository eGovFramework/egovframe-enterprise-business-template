package egovframework.let.sym.ccm.cca.web;

import org.egovframe.rte.fdl.property.EgovPropertyService;
import org.egovframe.rte.ptl.mvc.tags.ui.pagination.PaginationInfo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.ModelMap;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;

import egovframework.com.cmm.util.EgovAuthorHelper;
import egovframework.com.cmm.LoginVO;
import egovframework.let.sym.ccm.cca.service.CmmnCode;
import egovframework.let.sym.ccm.cca.service.CmmnCodeVO;
import egovframework.let.sym.ccm.cca.service.EgovCcmCmmnCodeManageService;
import egovframework.let.sym.ccm.ccc.service.CmmnClCode;
import egovframework.let.sym.ccm.ccc.service.CmmnClCodeVO;
import egovframework.let.sym.ccm.ccc.service.EgovCcmCmmnClCodeManageService;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

/**
 *
 * 공통코드에 관한 요청을 받아 서비스 클래스로 요청을 전달하고 서비스클래스에서 처리한 결과를 웹 화면으로 전달을 위한 Controller를 정의한다
 * @author 공통서비스 개발팀 이중호
 * @since 2009.04.01
 * @version 1.0
 * @see
 *
 * <pre>
 * << 개정이력(Modification Information) >>
 *
 *   수정일      수정자           수정내용
 *  -------    --------    ---------------------------
 *   2009.04.01  이중호          최초 생성
 *   2011.08.31  JJY            경량환경 템플릿 커스터마이징버전 생성
 *
 * </pre>
 */
@Controller
public class EgovCcmCmmnCodeManageController {
	
	private static final Logger LOGGER = LoggerFactory.getLogger(EgovCcmCmmnCodeManageController.class);

	@Resource(name = "CmmnCodeManageService")
    private EgovCcmCmmnCodeManageService cmmnCodeManageService;

	@Resource(name = "CmmnClCodeManageService")
    private EgovCcmCmmnClCodeManageService cmmnClCodeManageService;

    /** EgovPropertyService */
    @Resource(name = "propertiesService")
    protected EgovPropertyService propertiesService;

	/**
	 * 공통코드를 삭제한다.
	 * @param loginVO
	 * @param cmmnCode
	 * @param model
	 * @return "forward:/sym/ccm/cca/EgovCcmCmmnCodeList.do"
	 * @throws Exception
	 */
    @RequestMapping(value="/sym/ccm/cca/EgovCcmCmmnCodeRemove.do", method = RequestMethod.POST)
	public String deleteCmmnCode (@ModelAttribute("loginVO") LoginVO loginVO
			, CmmnCode cmmnCode
			, ModelMap model
			) throws Exception {
		// 등록자 본인만 수정/삭제할 수 있다.
		CmmnCode registered = cmmnCodeManageService.selectCmmnCodeDetail(cmmnCode);
		if (registered == null || !EgovAuthorHelper.isRegister(registered.getFrstRegisterId())) {
			return "cmm/error/accessDenied";
		}

    	cmmnCodeManageService.deleteCmmnCode(cmmnCode);
        return "forward:/sym/ccm/cca/EgovCcmCmmnCodeList.do";
	}

	/**
	 * 공통코드 등록 화면으로 이동 (GET)
	 * @param model
	 * @return "/cmm/sym/ccm/EgovCcmCmmnCodeRegist"
	 * @throws Exception
	 */
	@GetMapping(value = "/sym/ccm/cca/EgovCcmCmmnCodeRegist.do")
	public String insertCmmnCodeView(ModelMap model) throws Exception {
		CmmnClCodeVO searchVO = new CmmnClCodeVO();
		searchVO.setRecordCountPerPage(999999);
		searchVO.setFirstIndex(0);
		searchVO.setSearchCondition("CodeList");
		model.addAttribute("cmmnClCode", cmmnClCodeManageService.selectCmmnClCodeList(searchVO));
		model.addAttribute("cmmnCode", new CmmnCode());
		return "/cmm/sym/ccm/EgovCcmCmmnCodeRegist";
	}

	/**
	 * 공통코드를 등록한다 (POST)
	 * @param loginVO
	 * @param cmmnCode
	 * @param bindingResult
	 * @param model
	 * @return "/cmm/sym/ccm/EgovCcmCmmnCodeRegist"
	 * @throws Exception
	 */
	@PostMapping(value = "/sym/ccm/cca/EgovCcmCmmnCodeRegist.do")
	public String insertCmmnCode(@ModelAttribute("loginVO") LoginVO loginVO,
			@Valid @ModelAttribute("cmmnCode") CmmnCode cmmnCode, BindingResult bindingResult, ModelMap model)
			throws Exception {

		// Validation 오류가 발생하면 등록 화면으로 돌아감
		if (bindingResult.hasErrors()) {
			// 분류코드 목록 다시 조회
			CmmnClCodeVO searchVO = new CmmnClCodeVO();
			searchVO.setRecordCountPerPage(999999);
			searchVO.setFirstIndex(0);
			searchVO.setSearchCondition("CodeList");
			model.addAttribute("cmmnClCode", cmmnClCodeManageService.selectCmmnClCodeList(searchVO));
			model.addAttribute("cmmnCode", cmmnCode);
			return "/cmm/sym/ccm/EgovCcmCmmnCodeRegist";
		}

		cmmnCode.setFrstRegisterId(EgovAuthorHelper.getLoginUniqId());
		cmmnCodeManageService.insertCmmnCode(cmmnCode);
		return "forward:/sym/ccm/cca/EgovCcmCmmnCodeList.do";
	}

	/**
	 * 공통코드 상세항목을 조회한다.
	 * @param loginVO
	 * @param cmmnCode
	 * @param model
	 * @return "cmm/sym/ccm/EgovCcmCmmnCodeDetail"
	 * @throws Exception
	 */
	@RequestMapping(value="/sym/ccm/cca/EgovCcmCmmnCodeDetail.do")
 	public String selectCmmnCodeDetail (@ModelAttribute("loginVO") LoginVO loginVO
 			, CmmnCode cmmnCode
 			, ModelMap model
 			) throws Exception {
		CmmnCode vo =cmmnCodeManageService.selectCmmnCodeDetail(cmmnCode);
		model.addAttribute("result", vo);
		// 등록자 본인에게만 수정/삭제 버튼을 노출한다.
		model.addAttribute("isRegister", vo != null && EgovAuthorHelper.isRegister(vo.getFrstRegisterId()));

		return "cmm/sym/ccm/EgovCcmCmmnCodeDetail";
	}

    /**
	 * 공통코드 목록을 조회한다.
     * @param loginVO
     * @param searchVO
     * @param model
     * @return "/cmm/sym/ccm/EgovCcmCmmnCodeList"
     * @throws Exception
     */
    @RequestMapping(value="/sym/ccm/cca/EgovCcmCmmnCodeList.do")
	public String selectCmmnCodeList (@ModelAttribute("loginVO") LoginVO loginVO
			, @ModelAttribute("searchVO") CmmnCodeVO searchVO
			, ModelMap model
			) throws Exception {
    	/** EgovPropertyService.sample */
    	searchVO.setPageUnit(propertiesService.getInt("pageUnit"));
    	searchVO.setPageSize(propertiesService.getInt("pageSize"));

    	/** pageing */
    	PaginationInfo paginationInfo = new PaginationInfo();
		paginationInfo.setCurrentPageNo(searchVO.getPageIndex());
		paginationInfo.setRecordCountPerPage(searchVO.getPageUnit());
		paginationInfo.setPageSize(searchVO.getPageSize());

		searchVO.setFirstIndex(paginationInfo.getFirstRecordIndex());
		searchVO.setLastIndex(paginationInfo.getLastRecordIndex());
		searchVO.setRecordCountPerPage(paginationInfo.getRecordCountPerPage());

        model.addAttribute("resultList", cmmnCodeManageService.selectCmmnCodeList(searchVO));

        int totCnt =cmmnCodeManageService.selectCmmnCodeListTotCnt(searchVO);
		paginationInfo.setTotalRecordCount(totCnt);
        model.addAttribute("paginationInfo", paginationInfo);

        return "/cmm/sym/ccm/EgovCcmCmmnCodeList";
	}

	/**
	 * 공통코드 수정 화면으로 이동 (GET)
	 * @param loginVO
	 * @param cmmnCode
	 * @param model
	 * @return "/cmm/sym/ccm/EgovCcmCmmnCodeModify"
	 * @throws Exception
	 */
	@GetMapping(value = "/sym/ccm/cca/EgovCcmCmmnCodeModify.do")
	public String updateCmmnCodeView(@ModelAttribute("loginVO") LoginVO loginVO, CmmnCode cmmnCode, ModelMap model)
			throws Exception {
		// 등록자 본인만 수정/삭제할 수 있다.
		CmmnCode registered = cmmnCodeManageService.selectCmmnCodeDetail(cmmnCode);
		if (registered == null || !EgovAuthorHelper.isRegister(registered.getFrstRegisterId())) {
			return "cmm/error/accessDenied";
		}

		CmmnCode vo = cmmnCodeManageService.selectCmmnCodeDetail(cmmnCode);
		model.addAttribute("cmmnCode", vo);
		return "/cmm/sym/ccm/EgovCcmCmmnCodeModify";
	}

	/**
	 * 공통코드를 수정한다 (POST)
	 * @param loginVO
	 * @param cmmnCode
	 * @param bindingResult
	 * @param model
	 * @param request
	 * @return "/cmm/sym/ccm/EgovCcmCmmnCodeModify"
	 * @throws Exception
	 */
	@PostMapping(value = "/sym/ccm/cca/EgovCcmCmmnCodeModify.do")
	public String updateCmmnCode(@ModelAttribute("loginVO") LoginVO loginVO,
			@Valid @ModelAttribute("cmmnCode") CmmnCode cmmnCode, BindingResult bindingResult, ModelMap model,
			HttpServletRequest request)
			throws Exception {
		// 등록자 본인만 수정/삭제할 수 있다.
		CmmnCode registered = cmmnCodeManageService.selectCmmnCodeDetail(cmmnCode);
		if (registered == null || !EgovAuthorHelper.isRegister(registered.getFrstRegisterId())) {
			return "cmm/error/accessDenied";
		}


		// codeId와 clCode는 수정 불가이므로 항상 원본 값으로 보장
		if (cmmnCode.getCodeId() != null && !cmmnCode.getCodeId().isEmpty()) {
			CmmnCode tempCode = new CmmnCode();
			tempCode.setCodeId(cmmnCode.getCodeId());
			CmmnCode originalData = cmmnCodeManageService.selectCmmnCodeDetail(tempCode);
			if (originalData != null) {
				// codeId와 clCode는 항상 원본 값으로 설정 (중복 방지)
				// clCodeNm도 함께 설정하여 화면에 표시되도록 함
				cmmnCode.setCodeId(originalData.getCodeId());
				cmmnCode.setClCode(originalData.getClCode());
				cmmnCode.setClCodeNm(originalData.getClCodeNm());
			} else {
				
				LOGGER.debug("원본 데이터 조회 실패: codeId=" + cmmnCode.getCodeId());
			}
		} else {
			LOGGER.debug("codeId가 null이거나 비어있음");
		}

		// clCodeNm이 여전히 없고 clCode가 있다면, clCode로 직접 조회
		if ((cmmnCode.getClCodeNm() == null || cmmnCode.getClCodeNm().isEmpty()) 
				&& cmmnCode.getClCode() != null && !cmmnCode.getClCode().isEmpty()) {
			try {
				CmmnClCode tempClCode = new egovframework.let.sym.ccm.ccc.service.CmmnClCode();
				tempClCode.setClCode(cmmnCode.getClCode());
				CmmnClCode clCodeData = cmmnClCodeManageService.selectCmmnClCodeDetail(tempClCode);
				if (clCodeData != null) {
					cmmnCode.setClCodeNm(clCodeData.getClCodeNm());
					LOGGER.debug("clCode로 직접 조회하여 clCodeNm 설정: " + cmmnCode.getClCodeNm());
				}
			} catch (DataAccessException e) {
				LOGGER.debug("clCode로 clCodeNm 조회 중 오류: " + e.getMessage());
			}
		}

		// Validation 오류가 발생하면 수정 화면으로 돌아감
		if (bindingResult.hasErrors()) {
			model.addAttribute("cmmnCode", cmmnCode);
			return "/cmm/sym/ccm/EgovCcmCmmnCodeModify";
		}

		cmmnCode.setLastUpdusrId(EgovAuthorHelper.getLoginUniqId());
		cmmnCodeManageService.updateCmmnCode(cmmnCode);
		return "forward:/sym/ccm/cca/EgovCcmCmmnCodeList.do";
	}

}