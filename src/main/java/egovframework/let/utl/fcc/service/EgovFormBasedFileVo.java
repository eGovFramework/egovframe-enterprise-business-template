package egovframework.let.utl.fcc.service;

import java.io.Serializable;

import lombok.Getter;
import lombok.Setter;

/**
 * Form-based File Upload VO
 *
 * <pre>
 * 2009.08.26 한성곤 최초 생성
 * </pre>
 *
 * @author 공통컴포넌트 개발팀 한성곤
 * @since 2009.08.26
 */
@Getter
@Setter
@SuppressWarnings("serial")
public class EgovFormBasedFileVo implements Serializable {
    /** 파일명 */
    private String fileName = "";
    /** ContextType */
    private String contentType = "";
    /** 하위 디렉토리 지정 */
    private String serverSubPath = "";
    /** 물리적 파일명 */
    private String physicalName = "";
    /** 파일 사이즈 */
    private long size = 0L;
}
