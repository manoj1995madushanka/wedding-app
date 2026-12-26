package samples;

import com.weddingapp.shared.AccountId;
import com.weddingapp.shared.District;
import com.weddingapp.shared.Money;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;
import org.hibernate.annotations.EmbeddedColumnNaming;

/** Shows how an entity uses the shared types. It is outside {@code com.weddingapp}, so other tests do not load it. */
@Entity
@Table(schema = "public", name = "sample_row")
public class SampleRow {

	@Id
	public UUID id;

	public AccountId accountId;

	@Enumerated(EnumType.STRING)
	public District district;

	@Embedded
	@EmbeddedColumnNaming("planned_%s")
	public Money planned;

	@Embedded
	@EmbeddedColumnNaming("agreed_%s")
	public Money agreed;
}
