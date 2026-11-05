import icon from "../../portal/assets/public-security-beian.png";
import "../../portal/filing.css";

export default function FilingLinks() {
  return <div className="filing-links">
    <a className="filing-link" href="https://beian.miit.gov.cn/" target="_blank" rel="noopener noreferrer">浙ICP备2026087238号-1</a>
    <a className="filing-link" href="https://beian.mps.gov.cn/#/query/webSearch?code=33010602015070" target="_blank" rel="noopener noreferrer"><img src={icon} width="20" height="20" alt="" aria-hidden="true" /><span>浙公网安备33010602015070号</span></a>
  </div>;
}
