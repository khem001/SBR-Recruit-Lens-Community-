package sbr.recruitlens.v08;
import android.content.Intent;import android.net.Uri;
/** Explicit user action only; browser fallback for dynamic/login-gated sites. */
public final class PortfolioActions {
 private PortfolioActions(){}
 public static Intent openForReview(String raw){PortfolioLink l=PortfolioLink.parse(raw);return new Intent(Intent.ACTION_VIEW,Uri.parse(l.uri.toASCIIString())).addCategory(Intent.CATEGORY_BROWSABLE);}
 public static Intent chooseExport(){return new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/pdf").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);}
}
